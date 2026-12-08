#!/usr/bin/env python3
"""Run SDK acceptance against a disposable, loopback-only execution client."""
import argparse
import json
import secrets
import shutil
import subprocess
import sys
import time
import uuid
from pathlib import Path

IMAGES = {
    'geth': 'ethereum/client-go:v1.17.11@sha256:737481a9112bf727fb90956f008ffc8d2e014cd27e436b2561b1d77815f358b1',
    'besu': 'hyperledger/besu:26.11.3@sha256:7d09df61d7d00e32084af11906125cfc5735a0c8925d503064c54141006a6152',
}
parser = argparse.ArgumentParser()
parser.add_argument('--client', choices=IMAGES, required=True)
parser.add_argument('--fork', choices=['osaka', 'amsterdam'], required=True)
parser.add_argument('--output', required=True)
args = parser.parse_args()
root = Path(__file__).resolve().parents[2]
output = Path(args.output).resolve()
output.mkdir(parents=True, exist_ok=False)
results = root / 'core/build/test-results/glamsterdamTest'
if results.exists():
    shutil.rmtree(results)
(output / 'source.txt').write_text(subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=root, text=True)
        + subprocess.check_output(['git', 'status', '--porcelain'], cwd=root, text=True))
genesis = json.loads((root / 'scripts/glamsterdam/genesis.json').read_text())
if args.fork == 'osaka':
    del genesis['config']['amsterdamTime']
assert 'bogotaTime' not in genesis['config']
(output / 'genesis.json').write_text(json.dumps(genesis, indent=2) + '\n')
(output / 'image.txt').write_text(IMAGES[args.client] + '\n')
jwt = output / 'engine.jwt'
jwt.write_text(secrets.token_hex(32))
jwt.chmod(0o644)  # Container user needs this ephemeral test-only secret.
name = 'web3j-acceptance-' + uuid.uuid4().hex[:12]
producer = None
created = False
try:
    cmd = ['docker', 'run', '-d', '--name', name, '-p', '127.0.0.1::8545', '-p', '127.0.0.1::8551',
           '-v', str(output / 'genesis.json') + ':/config/genesis.json:ro',
           '-v', str(jwt) + ':/config/engine.jwt:ro', IMAGES[args.client]]
    if args.client == 'geth':
        cmd += ['--override.genesis', '/config/genesis.json', '--datadir', '/tmp/geth', '--networkid', '1337',
                '--syncmode', 'full', '--nodiscover', '--maxpeers', '0', '--ipcdisable',
                '--http', '--http.addr', '0.0.0.0', '--http.api', 'eth,net,web3', '--http.vhosts', 'localhost',
                '--authrpc.addr', '0.0.0.0', '--authrpc.vhosts', 'localhost', '--authrpc.jwtsecret', '/config/engine.jwt']
    else:
        cmd += ['--genesis-file=/config/genesis.json', '--network-id=1337', '--data-path=/tmp/besu',
                '--rpc-http-enabled', '--rpc-http-host=0.0.0.0', '--rpc-http-api=ETH,NET,WEB3',
                '--host-allowlist=localhost', '--p2p-enabled=false', '--sync-mode=FULL',
                '--engine-rpc-enabled', '--engine-host-allowlist=localhost', '--engine-jwt-secret=/config/engine.jwt']
    subprocess.run(cmd, check=True)
    created = True
    ports = json.loads(subprocess.check_output(['docker', 'inspect', name]))[0]['NetworkSettings']['Ports']
    rpc = 'http://localhost:' + ports['8545/tcp'][0]['HostPort']
    engine = 'http://localhost:' + ports['8551/tcp'][0]['HostPort']
    with (output / 'producer.log').open('w') as log:
        producer = subprocess.Popen([sys.executable, str(root / 'scripts/glamsterdam/produce.py'),
            '--rpc', rpc, '--engine', engine, '--jwt', str(jwt), '--fork', args.fork,
            '--output', str(output / 'payloads')], stdout=log, stderr=subprocess.STDOUT)
        for _ in range(90):
            if producer.poll() is not None:
                raise RuntimeError('Block producer failed; see producer.log and client.log')
            if (output / 'payloads/ready').exists():
                break
            time.sleep(1)
        else:
            raise RuntimeError('No accepted test block after 90 seconds')
        subprocess.run([str(root / 'gradlew'), ':core:glamsterdamTest',
            '-PglamsterdamRpc=' + rpc, '-PglamsterdamClient=' + args.client,
            '-PglamsterdamFork=' + args.fork, '-PglamsterdamPayloads=' + str(output / 'payloads')], cwd=root, check=True, timeout=900)
        if producer.poll() is not None:
            raise RuntimeError('Block producer stopped during acceptance')
finally:
    if results.exists():
        shutil.copytree(results, output / 'test-results')
    if producer is not None:
        producer.terminate()
        try:
            producer.wait(timeout=10)
        except subprocess.TimeoutExpired:
            producer.kill()
            producer.wait()
    if created:
        with (output / 'client.log').open('w') as log:
            subprocess.run(['docker', 'logs', name], stdout=log, stderr=subprocess.STDOUT)
        subprocess.run(['docker', 'rm', '-f', name], check=True)
    jwt.unlink(missing_ok=True)
