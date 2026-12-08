#!/usr/bin/env python3
"""Drive an isolated EL test chain; never connect to a public network."""
import argparse
import base64
import hashlib
import hmac
import json
import time
import urllib.error
import urllib.request
from pathlib import Path
from urllib.parse import urlparse

parser = argparse.ArgumentParser()
parser.add_argument("--rpc", required=True)
parser.add_argument("--engine", required=True)
parser.add_argument("--jwt", required=True)
parser.add_argument("--fork", choices=["amsterdam", "osaka"], required=True)
parser.add_argument("--output", required=True)
parser.add_argument("--blocks", type=int, default=0)
args = parser.parse_args()
for url in [args.rpc, args.engine]:
    if urlparse(url).hostname not in ["localhost", "127.0.0.1", "::1"]:
        raise ValueError("Only loopback test chains are allowed")
secret = bytes.fromhex(Path(args.jwt).read_text().strip())
output = Path(args.output)
output.mkdir(parents=True, exist_ok=True)
zero = "0x" + "00" * 32

def b64(value):
    return base64.urlsafe_b64encode(value).rstrip(b"=").decode()

def call(method, params, engine=False):
    headers = {"Content-Type": "application/json"}
    if engine:
        message = b64(b'{"alg":"HS256","typ":"JWT"}') + "." + b64(json.dumps({"iat": int(time.time())}).encode())
        headers["Authorization"] = "Bearer " + message + "." + b64(hmac.new(secret, message.encode(), hashlib.sha256).digest())
    request = urllib.request.Request(args.engine if engine else args.rpc,
        json.dumps({"jsonrpc": "2.0", "id": 1, "method": method, "params": params}).encode(), headers)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            result = json.load(response)
    except urllib.error.HTTPError as error:
        raise RuntimeError(f"{method}: HTTP {error.code}: {error.read().decode()}") from error
    if "error" in result:
        raise RuntimeError(f"{method}: {result['error']}")
    return result["result"]

for attempt in range(60):
    try:
        assert call("eth_chainId", []) == "0x539", "Test chain ID must be 1337"
        break
    except (urllib.error.URLError, ConnectionError):
        time.sleep(1)
else:
    raise RuntimeError("Test client never became ready")

forkchoice = "engine_forkchoiceUpdatedV4" if args.fork == "amsterdam" else "engine_forkchoiceUpdatedV3"
get_payload = "engine_getPayloadV6" if args.fork == "amsterdam" else "engine_getPayloadV5"
new_payload = "engine_newPayloadV5" if args.fork == "amsterdam" else "engine_newPayloadV4"
count = 0
while args.blocks == 0 or count < args.blocks:
    head = call("eth_getBlockByNumber", ["latest", False])
    state = {key: head["hash"] for key in ["headBlockHash", "safeBlockHash", "finalizedBlockHash"]}
    timestamp = max(int(time.time()), int(head["timestamp"], 16) + 1)
    attributes = {"timestamp": hex(timestamp), "prevRandao": zero,
        "suggestedFeeRecipient": "0x1111111111111111111111111111111111111111",
        "withdrawals": [], "parentBeaconBlockRoot": zero}
    if args.fork == "amsterdam":
        attributes.update(slotNumber=hex(int(head["number"], 16) + 1), targetGasLimit=head["gasLimit"])
    choice_params = [state, attributes] + ([None] if args.fork == "amsterdam" else [])
    choice = call(forkchoice, choice_params, True)
    if choice["payloadStatus"]["status"] != "VALID" or choice.get("payloadId") is None:
        raise RuntimeError(f"Invalid forkchoice: {choice}")
    time.sleep(0.5)
    built = call(get_payload, [choice["payloadId"]], True)
    payload = built["executionPayload"]
    imported = call(new_payload, [payload, [], zero, built["executionRequests"]], True)
    if imported["status"] != "VALID":
        raise RuntimeError(f"Invalid payload: {imported}")
    state = {key: payload["blockHash"] for key in state}
    canonical = call(forkchoice, [state, None] + ([None] if args.fork == "amsterdam" else []), True)
    if canonical["payloadStatus"]["status"] != "VALID":
        raise RuntimeError(f"Invalid canonical head: {canonical}")
    if count == 0 or payload["transactions"]:
        built["blockHeader"] = call("eth_getBlockByHash", [payload["blockHash"], False])
        temporary = output / (payload["blockNumber"] + ".tmp")
        temporary.write_text(json.dumps(built, indent=2) + "\n")
        temporary.replace(output / (payload["blockNumber"] + ".json"))
    print(f"Accepted {payload['blockNumber']} {payload['blockHash']} txs={len(payload['transactions'])}", flush=True)
    count += 1
    (output / "ready").touch()
    time.sleep(0.5)
