#!/usr/bin/env python3
"""Controlled recovery of the original Web3j 6.2.0 publication."""

import base64
import json
import os
from pathlib import Path
import sys
import urllib.error
import urllib.request

PORTAL = "https://central.sonatype.com/api/v1/publisher/"
HOSTED_DEPLOYMENT = "d2601193-c048-42f1-b83d-57a89db78ca5"
STATES = {"PENDING", "VALIDATING", "VALIDATED", "PUBLISHING", "PUBLISHED", "FAILED"}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


class Portal:
    def __init__(self):
        username = os.environ["JRELEASER_MAVENCENTRAL_CENTRAL_USERNAME"]
        password = os.environ["JRELEASER_MAVENCENTRAL_CENTRAL_PASSWORD"]
        if not username or not password:
            raise RuntimeError("Sonatype credentials are not configured")
        self.token = base64.b64encode(f"{username}:{password}".encode()).decode()
        self.secrets = (username, password, self.token)
        self.opener = urllib.request.build_opener(NoRedirect())
        if os.environ.get("GITHUB_ACTIONS") == "true":
            print(f"::add-mask::{self.token}", flush=True)

    def sanitize(self, text):
        for secret in self.secrets:
            text = text.replace(secret, "[REDACTED]")
        return text

    def status(self, deployment_id):
        if deployment_id != HOSTED_DEPLOYMENT:
            raise RuntimeError("Only the original hosted-providers deployment may be inspected")
        request = urllib.request.Request(
            PORTAL + "status?id=" + deployment_id,
            data=b"",
            headers={"Authorization": "Bearer " + self.token, "Accept": "application/json"},
            method="POST",
        )
        try:
            with self.opener.open(request, timeout=60) as response:
                result = json.load(response)
        except urllib.error.HTTPError as error:
            detail = self.sanitize(error.read(65536).decode(errors="replace"))
            raise RuntimeError(f"Sonatype status HTTP {error.code}: {detail[:4000]}") from None
        if result.get("deploymentId") != deployment_id:
            raise RuntimeError("Unexpected Sonatype deployment ID")
        if result.get("deploymentState") not in STATES:
            raise RuntimeError("Unknown Sonatype deployment state")
        return {
            key: result.get(key)
            for key in ("deploymentId", "deploymentName", "deploymentState", "purls", "errors")
        }


def main():
    if sys.argv[1:] != ["inspect"]:
        raise RuntimeError("Only read-only inspection is enabled")
    portal = Portal()
    status = portal.status(HOSTED_DEPLOYMENT)
    rendered = portal.sanitize(json.dumps(status, indent=2))
    destination = Path("recovery/hosted-status.json")
    destination.parent.mkdir(parents=True, exist_ok=True)
    destination.write_text(rendered + "\n")
    print(rendered)
    if "GITHUB_OUTPUT" in os.environ:
        with open(os.environ["GITHUB_OUTPUT"], "a") as output:
            output.write("state=" + status["deploymentState"] + "\n")
            errors = status.get("errors") or {}
            common = errors.get("common", [])
            retryable = (
                status["deploymentState"] == "FAILED"
                and set(errors) == {"common"}
                and len(common) == 1
                and common[0].startswith(
                    "Publishing blocked: your organization has reached its monthly release count limit."
                )
            )
            output.write("retryable=" + str(retryable).lower() + "\n")


if __name__ == "__main__":
    main()
