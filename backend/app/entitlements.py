from __future__ import annotations

import base64
import hashlib
import hmac
import json
from typing import Any

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec

from app.config import Settings

SIGNATURE_ALGORITHM = "ECDSA_P256_SHA256"

# Cache derived/loaded keys per (pem, secret) tuple so tests with distinct secrets stay isolated
_KEY_CACHE: dict[tuple[str, str], tuple[ec.EllipticCurvePrivateKey, str, str]] = {}


def _b64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _load_or_derive_keypair(settings: Settings) -> tuple[ec.EllipticCurvePrivateKey, str, str]:
    pem = settings.entitlements_private_key_pem.strip()
    cache_key = (pem, settings.jwt_secret)
    cached = _KEY_CACHE.get(cache_key)
    if cached is not None:
        return cached

    if pem:
        normalized_pem = pem.replace("\\n", "\n").encode("utf-8")
        private_key = serialization.load_pem_private_key(normalized_pem, password=None)
        if not isinstance(private_key, ec.EllipticCurvePrivateKey):
            raise RuntimeError("ENTITLEMENTS_PRIVATE_KEY_PEM must be an EC P-256 private key")
    else:
        # Deterministic derivation from jwt_secret so restarts preserve the public key
        # without requiring an extra manual secret when not explicitly overridden.
        seed = hashlib.sha256(f"petpulse-entitlements-v1:{settings.jwt_secret}".encode("utf-8")).digest()
        # Clamp strictly into [1, n-1] for secp256r1
        n = 0xFFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551
        private_value = (int.from_bytes(seed, "big") % (n - 1)) + 1
        private_key = ec.derive_private_key(private_value, ec.SECP256R1())

    pub_spki = private_key.public_key().public_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PublicFormat.SubjectPublicKeyInfo,
    )
    pub_spki_b64 = base64.b64encode(pub_spki).decode("ascii")
    key_id = hashlib.sha256(pub_spki).hexdigest()[:12]

    entry = (private_key, pub_spki_b64, key_id)
    if len(_KEY_CACHE) > 16:
        _KEY_CACHE.clear()
    _KEY_CACHE[cache_key] = entry
    return entry


def get_public_key_info(settings: Settings) -> dict[str, str]:
    _, pub_spki_b64, key_id = _load_or_derive_keypair(settings)
    return {
        "algorithm": SIGNATURE_ALGORITHM,
        "keyId": key_id,
        "publicKeySpkiBase64": pub_spki_b64,
    }


def sign_entitlements_token(payload: dict[str, Any], settings: Settings) -> str:
    private_key, _, key_id = _load_or_derive_keypair(settings)
    full_payload = {**payload, "kid": key_id}
    raw_json = json.dumps(full_payload, ensure_ascii=False, separators=(",", ":"), sort_keys=True).encode("utf-8")
    payload_b64 = _b64url_encode(raw_json)
    sig_der = private_key.sign(payload_b64.encode("ascii"), ec.ECDSA(hashes.SHA256()))
    return f"{payload_b64}.{_b64url_encode(sig_der)}"


def canonicalize_email_for_trial(email: str) -> str:
    """Normalize common alias tricks (+tag and Gmail dots) to prevent free AI trial farming."""
    normalized = email.strip().lower()
    if "@" not in normalized:
        return normalized
    local, domain = normalized.split("@", 1)
    if domain in ("googlemail.com", "gmail.com"):
        domain = "gmail.com"
        local = local.split("+", 1)[0].replace(".", "")
    elif domain in ("yandex.ru", "ya.ru", "yandex.com"):
        domain = "yandex.ru"
        local = local.split("+", 1)[0].replace(".", "-")
    else:
        local = local.split("+", 1)[0]
    return f"{local}@{domain}"


def hash_trial_identity(kind: str, value: str, settings: Settings) -> str:
    return hmac.new(
        settings.jwt_secret.encode("utf-8"),
        f"trial:{kind}:{value}".encode("utf-8"),
        hashlib.sha256,
    ).hexdigest()


def hash_trial_email(email: str, settings: Settings) -> str:
    return hash_trial_identity("email", canonicalize_email_for_trial(email), settings)


def hash_trial_ip(client_ip: str, settings: Settings) -> str:
    return hash_trial_identity("ip", (client_ip or "unknown").strip()[:64], settings)
