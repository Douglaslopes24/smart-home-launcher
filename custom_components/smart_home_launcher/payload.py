"""Normalização dos alertas, sem dependência do Home Assistant (testável com pytest).

O app aceita os mesmos campos e é tolerante; aqui a validação é mais rígida, para o erro
aparecer na hora em que a automação roda, e não num alerta que nunca chega.
"""

from __future__ import annotations

from collections.abc import Callable, Mapping
from typing import Any

SOURCE = "smart_home_launcher"

PRIORITIES = ("low", "normal", "high", "critical")
STYLES = ("banner", "card", "fullscreen")
SOUNDS = ("default", "alarm", "none")
ANIMATIONS = ("slide", "fade", "scale", "pulse")

TEXT_FIELDS = ("title", "message", "icon", "image", "camera", "color", "open", "tag")
ALLOWED_FIELDS = frozenset(
    TEXT_FIELDS + ("id", "sound", "priority", "duration", "style", "animation", "actions", "targets")
)

MAX_TITLE = 120
MAX_MESSAGE = 1000
MAX_ACTIONS = 4


class AlertError(ValueError):
    """Dados de alerta inválidos (a mensagem vai para o log da automação)."""


def _text(value: Any) -> str | None:
    if value is None:
        return None
    text = str(value).strip()
    return text or None


def _choice(name: str, value: Any, options: tuple[str, ...]) -> str | None:
    text = _text(value)
    if text is None:
        return None
    text = text.lower()
    if text not in options:
        raise AlertError(f"{name} deve ser um de: {', '.join(options)} (recebido: {value!r})")
    return text


def _targets(value: Any) -> list[str]:
    if value is None:
        return []
    items = value if isinstance(value, (list, tuple)) else str(value).split(",")
    return [t for t in (_text(i) for i in items) if t]


def _actions(value: Any) -> list[dict[str, Any]]:
    if value is None:
        return []
    if not isinstance(value, (list, tuple)):
        raise AlertError("actions deve ser uma lista")
    out: list[dict[str, Any]] = []
    for raw in value:
        if not isinstance(raw, Mapping):
            raise AlertError("cada item de actions deve ter title e, opcionalmente, service, data, open e dismiss")
        title = _text(raw.get("title"))
        if not title:
            raise AlertError("todo botão precisa de title")
        action: dict[str, Any] = {"title": title[:40]}
        service = _text(raw.get("service") or raw.get("action"))
        if service is not None:
            if service.count(".") != 1:
                raise AlertError(f"service deve ser dominio.servico (recebido: {service!r})")
            action["service"] = service
        data = raw.get("data")
        if data is not None:
            if not isinstance(data, Mapping):
                raise AlertError("data de um botão deve ser um objeto")
            action["data"] = dict(data)
        open_target = _text(raw.get("open"))
        if open_target is not None:
            action["open"] = open_target
        if "dismiss" in raw:
            action["dismiss"] = bool(raw["dismiss"])
        out.append(action)
    if len(out) > MAX_ACTIONS:
        raise AlertError(f"no máximo {MAX_ACTIONS} botões por alerta")
    return out


def normalize_alert(data: Mapping[str, Any], new_id: Callable[[], str]) -> dict[str, Any]:
    """Valida e limpa os dados de um alerta; devolve o que vai para o app."""
    unknown = set(data) - ALLOWED_FIELDS
    if unknown:
        raise AlertError(f"campos desconhecidos: {', '.join(sorted(unknown))}")

    out: dict[str, Any] = {}
    for field in TEXT_FIELDS:
        text = _text(data.get(field))
        if text is not None:
            out[field] = text
    if "title" in out:
        out["title"] = out["title"][:MAX_TITLE]
    if "message" in out:
        out["message"] = out["message"][:MAX_MESSAGE]
    if "title" not in out and "message" not in out:
        raise AlertError("informe title ou message")
    if "camera" in out and not out["camera"].startswith("camera."):
        raise AlertError("camera deve ser uma entidade camera.*")

    for name, options in (("priority", PRIORITIES), ("style", STYLES), ("sound", SOUNDS), ("animation", ANIMATIONS)):
        choice = _choice(name, data.get(name), options)
        if choice is not None:
            out[name] = choice

    if data.get("duration") is not None:
        try:
            out["duration"] = max(0, min(3600, int(float(data["duration"]))))
        except (TypeError, ValueError) as err:
            raise AlertError(f"duration deve ser um número de segundos (recebido: {data['duration']!r})") from err

    actions = _actions(data.get("actions"))
    if actions:
        out["actions"] = actions
    targets = _targets(data.get("targets"))
    if targets:
        out["targets"] = targets

    out["id"] = _text(data.get("id")) or new_id()
    out["source"] = SOURCE
    return out


def normalize_clear(data: Mapping[str, Any]) -> dict[str, Any]:
    """Pedido para apagar alertas pela etiqueta (tag) ou pelo id."""
    tag = _text(data.get("tag"))
    alert_id = _text(data.get("id"))
    if tag is None and alert_id is None:
        raise AlertError("informe tag ou id do alerta a apagar")
    out: dict[str, Any] = {"clear": True, "source": SOURCE}
    if tag is not None:
        out["tag"] = tag
    if alert_id is not None:
        out["id"] = alert_id
    targets = _targets(data.get("targets"))
    if targets:
        out["targets"] = targets
    return out
