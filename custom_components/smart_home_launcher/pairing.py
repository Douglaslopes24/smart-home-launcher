"""Códigos de pareamento e limite de tentativas, sem dependência do Home Assistant."""

from __future__ import annotations

import hmac
import secrets
import time
from collections.abc import Callable
from typing import Literal

# Sem letras/números que se confundem (0/O, 1/I/L).
ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
CODE_LENGTH = 8

CheckResult = Literal["ok", "invalid", "expired", "locked"]


def new_code(choice: Callable[[str], str] = secrets.choice) -> str:
    return "".join(choice(ALPHABET) for _ in range(CODE_LENGTH))


def normalize(code: str) -> str:
    """Aceita o código como a pessoa digitar: minúsculas, espaços ou hífen."""
    return "".join(ch for ch in code.upper() if ch.isalnum())


def display(code: str) -> str:
    """"ABCD2345" → "ABCD-2345", mais fácil de ler e digitar."""
    return f"{code[:4]}-{code[4:]}" if len(code) == CODE_LENGTH else code


class PairingCodes:
    """Um código ativo por vez: vale por [ttl] segundos, uma única vez, e trava após erros."""

    def __init__(self, ttl: float, max_failures: int, clock: Callable[[], float] = time.monotonic) -> None:
        self._ttl = ttl
        self._max_failures = max_failures
        self._clock = clock
        self._code: str | None = None
        self._expires = 0.0
        self._failures = 0

    def issue(self) -> str:
        """Gera um código novo (o anterior deixa de valer)."""
        self._code = new_code()
        self._expires = self._clock() + self._ttl
        self._failures = 0
        return self._code

    @property
    def active(self) -> bool:
        return self._code is not None and self._clock() < self._expires

    def seconds_left(self) -> int:
        return max(0, int(self._expires - self._clock())) if self._code else 0

    def check(self, typed: str) -> CheckResult:
        if self._code is None:
            return "invalid"
        if self._clock() >= self._expires:
            self._code = None
            return "expired"
        if hmac.compare_digest(normalize(typed).encode(), self._code.encode()):
            self._code = None  # uso único
            return "ok"
        self._failures += 1
        if self._failures >= self._max_failures:
            self._code = None
            return "locked"
        return "invalid"


class RateLimiter:
    """No máximo [attempts] tentativas por chave (endereço IP) a cada [window] segundos."""

    def __init__(self, attempts: int, window: float, clock: Callable[[], float] = time.monotonic) -> None:
        self._attempts = attempts
        self._window = window
        self._clock = clock
        self._hits: dict[str, list[float]] = {}

    def allow(self, key: str) -> bool:
        now = self._clock()
        recent = [t for t in self._hits.get(key, []) if now - t < self._window]
        if len(recent) >= self._attempts:
            self._hits[key] = recent
            return False
        recent.append(now)
        self._hits[key] = recent
        return True
