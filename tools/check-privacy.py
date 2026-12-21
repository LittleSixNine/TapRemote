"""Check the Git index, not the working tree. Never print matching content."""
import gzip
import io
import os
from pathlib import PurePosixPath
import re
import subprocess
import sys
import zlib

# Check tracked files even if they were force-added or later ignored.
BLOCKED = re.compile(
    r"(?i)(?:^|/)(?:\.env(?:\..*)?|\.local\.env|\.DS_Store|\._[^/]*|\.netrc|\.npmrc|"
    r"adbkey[^/]*|id_(?:rsa|dsa|ecdsa|ed25519)[^/]*|(?:signing|keystore|local)\.properties|"
    r"google-services\.json|service-account[^/]*\.json)$|"
    r"\.(?:jks|keystore|pem|key|p12|pfx|jceks|pkcs12|kdbx|p8|ppk|mobileprovision|cer|der|crt|"
    r"apk|aab|idsig|log|hprof|adb|ab|pcap(?:ng)?|bak|swp|db|sqlite\d*|trace|dmp|ovpn|"
    r"gpg|asc|kdb|p7[bcs]|ssh|csr)(?:\.|$)"
)
RULES = {
    "private key": rb"-----BEGIN (?:[A-Z0-9 ]+ )?PRIVATE KEY-----|PuTTY-User-Key-File-[0-9]",
    "access token": rb"(?:gh[pousr]_|github_pat_|AKIA|ASIA|AIza|xox[baprs]-|sk-)[a-zA-Z0-9_-]{16,}",
    "authorization": rb"(?i)\bBearer\s+[a-z0-9._~+/-]{16,}|https?://[^/\s:@]+:[^/\s@]+@",
    "embedded secret": rb"""(?i)(?:password|passwd|passphrase|api[_-]?key|token|client[_-]?secret|private[_-]?key|pairing[_-]?key|access[_-]?key|pin)["']?\s*[:=]\s*["'][^"'\r\n]{4,}["']""",
    "credential setting": rb"(?im)^\s*(?:export\s+)?[\w.-]*(?:password|passwd|api_key|token|secret)\s*[:=]\s*[^\s$\"']{4,}",
    "pairing code": rb"(?i)\b(?:pin|pairing[_-]?code)\s*[:=]\s*\d{4,8}\b",
    "secret parameter": rb"(?i)[?&](?:access_token|token|x-amz-signature|api_key|secret|signature)=[^\s&]{6,}",
    "device address": rb"(?i)\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\b",
    "local path": rb"(?i)(?:/(?:Users|home)/|[a-z]:[\\/]Users[\\/]|/private/var/folders[/])[^/\\\s]+[/\\]",
    "email address": rb"(?i)\b[a-z0-9._%+-]+@(?!users\.noreply\.github\.com\b)[a-z0-9.-]+\.[a-z]{2,}\b",
    "private network": rb"(?<![0-9.])(?:192\.168|10\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01]))(?:\.\d{1,3}){2}\b",
}
PATTERNS = {label: re.compile(expr) for label, expr in RULES.items()}
MAX_SIZE = 20 * 1024 * 1024


def inspect(path, data):
    if BLOCKED.search(path) or PurePosixPath(path).parts[0] in {
        "build", ".tools", ".cache", "private", "captures", "dist", "release", ".ssh", ".aws"
    }:
        return "private filename"
    if data.startswith(b"\x1f\x8b"):
        with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
            data = stream.read(MAX_SIZE + 1)
    if len(data) > MAX_SIZE:
        return "oversized file"
    if data.startswith((b"PK\x03\x04", b"\xfe\xed\xfe\xed", b"\xce\xce\xce\xce", b"0\x82")):
        return "archive or key container"
    if data.startswith((b"\x89PNG\r\n\x1a\n", b"GIF89a", b"GIF87a")):
        return
    if b"\0" in data:
        return "unrecognized binary"
    for label, pattern in PATTERNS.items():
        for hit in pattern.finditer(data):
            # Skip Kotlin qualified receivers in source files.
            if label == "email address" and path.endswith(".kt") and hit[0].startswith(b"this@"):
                continue
            if (label == "private network" and hit[0] == b"192.168." + b"1.20"
                    and path == "src/test/kotlin/com/tapremote/android/AppleTvRemoteTest.kt"):
                continue
            line = data.count(b"\n", 0, hit.start()) + 1
            return f"{label} (line {line})"


def main():
    entries = subprocess.check_output(["git", "ls-files", "--stage", "-z"]).split(b"\0")
    bad = 0
    with subprocess.Popen(["git", "cat-file", "--batch"], stdin=subprocess.PIPE, stdout=subprocess.PIPE) as git:
        for entry in entries[:-1]:
            meta, raw = entry.split(b"\t", 1)
            mode, oid, stage = meta.split()
            path = os.fsdecode(raw)
            if mode not in (b"100644", b"100755") or stage != b"0":
                issue = "link, submodule or unresolved merge"
            else:
                git.stdin.write(oid + b"\n")
                git.stdin.flush()
                _, kind, size = git.stdout.readline().split()
                if kind != b"blob" or int(size) > MAX_SIZE:
                    git.kill()
                    sys.exit(f"Unexpected or oversized object: {path!r}")
                data = git.stdout.read(int(size))
                if git.stdout.read(1) != b"\n":
                    sys.exit("Could not read Git object")
                try:
                    issue = inspect(path, data)
                except (OSError, EOFError, zlib.error):
                    issue = "invalid gzip"
            if issue:
                print(f"{path!r}: {issue}", file=sys.stderr)
                bad += 1
        git.stdin.close()
    if git.returncode or bad:
        sys.exit("Privacy check failed. Inspect locally before sharing.")
    print(f"Privacy check passed for {len(entries) - 1} indexed files.")


if __name__ == "__main__":
    main()
