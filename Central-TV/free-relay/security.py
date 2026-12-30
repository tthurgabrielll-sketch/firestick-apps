"""Verify genuine Alexa HTTPS requests, never trust a client-supplied root."""
import base64
import binascii
import functools
import http.client
import re
import ssl
import subprocess
import tempfile
import threading
import time
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlsplit

import certifi
from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import padding, rsa

HOST = "s3.amazonaws.com"
SAN = "echo-api.amazon.com"
_fetch_lock = threading.Lock()
_fetch_times = []
PEM = re.compile(rb"-----BEGIN CERTIFICATE-----\s+.*?-----END CERTIFICATE-----", re.S)

def certificate_path(url):
    if not isinstance(url, str) or len(url) > 512:
        raise ValueError("certificate URL")
    u = urlsplit(url)
    if (u.scheme != "https" or u.netloc not in (HOST, HOST + ":443")
            or u.query or u.fragment or not re.fullmatch(r"/echo\.api/[A-Za-z0-9_./-]+\.pem", u.path)
            or any(p in ("", ".", "..") for p in u.path[1:].split("/"))):
        raise ValueError("certificate URL")
    return u.path

def download_certificate(path):
    conn = http.client.HTTPSConnection(HOST, timeout=4, context=ssl.create_default_context(cafile=certifi.where()))
    try:
        conn.request("GET", path)
        response = conn.getresponse()
        if response.status != 200:
            raise ValueError("certificate response")
        data = response.read(65537)
        if len(data) > 65536:
            raise ValueError("certificate too large")
        return data
    finally:
        conn.close()

def validate_chain(data, trust_file=None):
    blocks = PEM.findall(data)
    if not 1 <= len(blocks) <= 8 or PEM.sub(b"", data).strip():
        raise ValueError("invalid certificate chain")
    certs = [x509.load_pem_x509_certificate(block) for block in blocks]
    leaf = certs[0]
    now = datetime.now(timezone.utc)
    if not leaf.not_valid_before_utc <= now <= leaf.not_valid_after_utc:
        raise ValueError("expired certificate")
    if SAN not in leaf.extensions.get_extension_for_class(x509.SubjectAlternativeName).value.get_values_for_type(x509.DNSName):
        raise ValueError("wrong certificate subject")
    try:
        if not leaf.extensions.get_extension_for_class(x509.KeyUsage).value.digital_signature:
            raise ValueError("invalid signing key usage")
    except x509.ExtensionNotFound:
        pass
    key = leaf.public_key()
    if not isinstance(key, rsa.RSAPublicKey) or key.key_size < 2048:
        raise ValueError("invalid signing key")
    # OpenSSL validates the complete chain using a locally trusted CA bundle,
    # never a root supplied as trusted by the request.
    with tempfile.TemporaryDirectory() as tmp:
        leaf_file = Path(tmp) / "leaf.pem"
        leaf_file.write_bytes(leaf.public_bytes(serialization.Encoding.PEM))
        args = ["openssl", "verify", "-CAfile", trust_file or certifi.where(), "-no-CApath", "-no-CAstore"]
        if len(certs) > 1:
            chain_file = Path(tmp) / "chain.pem"
            chain_file.write_bytes(b"".join(c.public_bytes(serialization.Encoding.PEM) for c in certs[1:]))
            args += ["-untrusted", str(chain_file)]
        args += [str(leaf_file)]
        result = subprocess.run(args, capture_output=True, timeout=4, check=False)
        if result.returncode != 0:
            raise ValueError("untrusted certificate chain")
    return leaf

# Only successful checks are cached and current certificate validity is always
# checked again. Time bucket bounds cache lifetime and maxsize bounds memory.
@functools.lru_cache(maxsize=8)
def cached_certificate(path, bucket):
    # Bound even failed downloads, avoiding unbounded external requests
    # from forged headers. Cached valid signing certs remain usable.
    with _fetch_lock:
        now = time.monotonic()
        _fetch_times[:] = [t for t in _fetch_times if now-t < 60]
        if len(_fetch_times) >= 8:
            raise ValueError("certificate retrieval limit")
        _fetch_times.append(now)
    return validate_chain(download_certificate(path))

def verify_alexa(headers, raw):
    path = certificate_path(headers.get("SignatureCertChainUrl"))
    signature = headers.get("Signature-256", "")
    if not isinstance(signature, str) or not 1 <= len(signature) <= 1024:
        raise ValueError("invalid request signature")
    try:
        sig = base64.b64decode(signature, validate=True)
    except binascii.Error as exc:
        raise ValueError("invalid signature encoding") from exc
    leaf = cached_certificate(path, int(time.time()) // 300)
    if not leaf.not_valid_before_utc <= datetime.now(timezone.utc) <= leaf.not_valid_after_utc:
        raise ValueError("expired certificate")
    leaf.public_key().verify(sig, raw, padding.PKCS1v15(), hashes.SHA256())
