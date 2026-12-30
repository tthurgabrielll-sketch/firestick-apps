#!/usr/bin/env python3
"""Run locally; never commit the resulting secrets."""
import hashlib
import secrets
token = secrets.token_hex(16)
pin = str(secrets.randbelow(90_000_000) + 10_000_000)
print("Token do APK (guarde em local privado):", token)
print("Código de voz (8 dígitos, vinculação única):", pin)
print("DeviceTokenHash=" + hashlib.sha256(token.encode()).hexdigest())
print("PairCodeHash=" + hashlib.sha256(pin.encode()).hexdigest())
