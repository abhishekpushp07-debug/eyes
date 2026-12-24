#!/usr/bin/env python3
"""Publish a reviewed Studio main commit only to its approved GitHub destination."""
import csv
import io
import json
from pathlib import Path
import re
import subprocess as sp
import sys

ROOT = Path(__file__).resolve().parents[1]
REPO = "abhishekpushp07-debug/eyes"
REPO_ID = 1508930662
URL = f"https://github.com/{REPO}.git"
MAIN = "refs/heads/main"
DENIED_FILE = re.compile(
    rb"(?i)(?:^|/)(?:\.env[^/]*|[^/]*\.env(?:\.[^/]*)?|\.netrc|\.npmrc|\.pypirc|\.git-credentials|"
    rb"id_(?:rsa|ecdsa|ed25519|dsa)[^/]*|(?:credentials|secrets|google-services|auth-token|"
    rb"service-account[^/]*|[^/]*service-account-key[^/]*)\.(?:json|toml|ya?ml)|passwords?\.txt|"
    rb"(?:local|key|keystore|signing|secrets)\.properties|[^/]*\.(?:pem|key|jks|keystore|kstore|"
    rb"pkcs12|kdbx|p8|p12|pfx|pk8|ppk|der|crt|cer|asc|gpg|mobileprovision|secrets|password))$"
)
DENIED_DATA = re.compile(
    rb"-----BEGIN (?:[A-Z0-9]+ )*PRIVATE KEY-----|\bgh[pours]_[A-Za-z0-9]{35,}|"
    rb"\bgithub_pat_[A-Za-z0-9_]{40,}|\b(?:AKIA|ASIA)[A-Z0-9]{16}\b|"
    rb"https?://[^\s/@:]+:[^\s/@]+@|\bxox[baprs]-[a-zA-Z0-9-]{18,}|"
    rb"(?im:^\s*(?:export\s+)?(?:password|passwd|access_token|client_secret|api_key|secret_key)"
    rb"\s*[:=]\s*[\"']?[^$\s{\"']{8,})"
)

def require(ok, reason):
    if not ok:
        raise SystemExit(reason)

def git(*args, data=None):
    return sp.check_output(["git", *args], cwd=ROOT, input=data)

def phases(revision):
    rows = csv.DictReader(io.StringIO(git("show", revision + ":docs/ledger.csv").decode()))
    return {r["id"] for r in rows if r["id"].endswith(".25") and r["status"] == "done"}

def audit(head):
    require(not git("status", "--porcelain"), "Review and commit outstanding files first.")
    paths = git("ls-files", "-z")
    names = git("log", "--format=", "--name-only", "-m", "-z", head)
    for raw in (paths + names).split(b"\0"):
        require(not DENIED_FILE.search(raw.strip()), "Sensitive filename in history. Review locally.")
    attrs = git("check-attr", "-z", "--cached", "filter", "--stdin", data=paths).split(b"\0")
    require(b"lfs" not in attrs[2::3], "Active LFS filter detected.")
    require(b"filter=lfs" not in git("show", head + ":.gitattributes"), "LFS attributes detected.")
    ids = git("rev-list", "--objects", "--no-object-names", head).splitlines()
    count = 0
    with sp.Popen(["git", "cat-file", "--batch"], cwd=ROOT, stdin=sp.PIPE, stdout=sp.PIPE) as proc:
        for oid in ids:
            proc.stdin.write(oid + b"\n")
            proc.stdin.flush()
            actual, kind, length = proc.stdout.readline().split()
            require(oid == actual and int(length) < 100*1024*1024, "Missing or oversized Git object.")
            data = proc.stdout.read(int(length))
            require(proc.stdout.read(1) == b"\n", "Incomplete object.")
            if kind in (b"blob", b"commit"):
                if data.startswith(b"version https://git-lfs.github.com/spec/") or DENIED_DATA.search(data):
                    raise SystemExit("Review sensitive content or LFS pointer in " + oid.decode())
                count += 1
        proc.stdin.close()
        require(proc.wait() == 0, "Git object read failed.")
    print(f"Checked {count} blobs and commits at {head}.")

def eyes_destination(visibility):
    result = sp.run(
        ["gh", "api", "--hostname", "github.com", "repos/" + REPO],
        stdout=sp.PIPE, stderr=sp.PIPE, cwd=ROOT,
    )
    if result.returncode:
        if b"404" in result.stderr:
            raise SystemExit("The Eyes repository is unavailable. Check access before publishing.")
        raise SystemExit("GitHub visibility could not be verified. No upload attempted.")
    data = json.loads(result.stdout)
    require(data["id"] == REPO_ID and data["full_name"] == REPO
            and data["permissions"]["push"] and not data["archived"], "Expected the writable Eyes repository.")
    require(visibility in ("public", "private") and data["visibility"] == visibility
            and data["private"] is (visibility == "private"), f"Expected Eyes to be {visibility}.")
    require(git("remote", "get-url", "--push", "origin").decode().strip() == URL, "Unexpected origin push URL.")
    require(git("ls-remote", "--get-url", URL).decode().strip() == URL, "Unexpected Git URL rewrite.")

def publish(head, *, visibility="public"):
    eyes_destination(visibility)
    current = git("ls-remote", "--refs", URL, MAIN).split()
    if current and current[0].decode() == head:
        print("Eyes main already matches", head)
        return
    if current:
        git("fetch", "--quiet", "--no-tags", URL, MAIN)
        require(sp.run(["git","merge-base","--is-ancestor","FETCH_HEAD",head],cwd=ROOT).returncode == 0,
                "Remote history differs. Integrate it before publishing.")
    require(head == git("rev-parse","HEAD").decode().strip(), "HEAD moved during verification.")
    eyes_destination(visibility)
    git("push", "--no-force", "--no-follow-tags", URL, head + ":" + MAIN)
    eyes_destination(visibility)
    require(git("ls-remote", "--refs", URL, MAIN).split()[:1] == [head.encode()], "Remote SHA mismatch.")
    print("Verified Eyes main", head)

def main(args):
    require(args in [[], ["--audit"], ["--after-phase"], ["--expect-private"],
                     ["--after-phase", "--expect-private"]],
            "Use --audit, or [--after-phase] [--expect-private].")
    after_phase = "--after-phase" in args
    if git("symbolic-ref","--quiet","--short","HEAD").strip() != b"main":
        if after_phase:
            return
        raise SystemExit("Switch to the reviewed Eyes main first.")
    head = git("rev-parse","HEAD").decode().strip()
    if after_phase and not phases(head) - phases(head + "^1"):
        return
    audit(head)
    if args != ["--audit"]:
        publish(head, visibility="private" if "--expect-private" in args else "public")

if __name__ == "__main__":
    main(sys.argv[1:])
