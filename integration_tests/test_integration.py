"""Testes da integração HACS que não precisam do Home Assistant instalado."""

from __future__ import annotations

import ast
import importlib.util
import json
import pathlib

import pytest
import yaml

ROOT = pathlib.Path(__file__).resolve().parents[1]
COMPONENT = ROOT / "custom_components" / "smart_home_launcher"

spec = importlib.util.spec_from_file_location("payload", COMPONENT / "payload.py")
payload = importlib.util.module_from_spec(spec)
spec.loader.exec_module(payload)


def new_id() -> str:
    return "gerado"


def test_alerta_completo():
    out = payload.normalize_alert(
        {
            "title": "  Porta aberta ",
            "message": "Entrada",
            "priority": "CRITICAL",
            "duration": "30",
            "camera": "camera.entrada",
            "targets": "Sala, Cozinha",
            "actions": [{"title": "Trancar", "service": "lock.lock", "data": {"entity_id": "lock.porta"}}, {"title": "Ok"}],
        },
        new_id,
    )
    assert out["title"] == "Porta aberta"
    assert out["priority"] == "critical"
    assert out["duration"] == 30
    assert out["targets"] == ["Sala", "Cozinha"]
    assert out["actions"][0] == {"title": "Trancar", "service": "lock.lock", "data": {"entity_id": "lock.porta"}}
    assert out["id"] == "gerado"
    assert out["source"] == "smart_home_launcher"


@pytest.mark.parametrize(
    "data, trecho",
    [
        ({"icon": "mdi:bell"}, "title ou message"),
        ({"title": "t", "priority": "urgentíssimo"}, "priority"),
        ({"title": "t", "camera": "light.sala"}, "camera"),
        ({"title": "t", "duration": "logo"}, "duration"),
        ({"title": "t", "actions": [{"service": "x.y"}]}, "title"),
        ({"title": "t", "actions": [{"title": "a", "service": "semponto"}]}, "dominio.servico"),
        ({"title": "t", "actions": [{"title": str(i)} for i in range(5)]}, "4 botões"),
        ({"title": "t", "cor": "azul"}, "desconhecidos"),
    ],
)
def test_erros_claros(data, trecho):
    with pytest.raises(payload.AlertError, match=trecho):
        payload.normalize_alert(data, new_id)


def test_limites_de_texto_e_duracao():
    out = payload.normalize_alert({"title": "x" * 500, "message": "y" * 5000, "duration": 99999}, new_id)
    assert len(out["title"]) == payload.MAX_TITLE
    assert len(out["message"]) == payload.MAX_MESSAGE
    assert out["duration"] == 3600


def test_apagar():
    assert payload.normalize_clear({"tag": "porta"}) == {"clear": True, "source": "smart_home_launcher", "tag": "porta"}
    with pytest.raises(payload.AlertError):
        payload.normalize_clear({})


def test_servicos_traducoes_e_campos_conferem():
    services = yaml.safe_load((COMPONENT / "services.yaml").read_text(encoding="utf-8"))
    assert set(services["send_alert"]["fields"]) == set(payload.ALLOWED_FIELDS)
    strings = json.loads((COMPONENT / "strings.json").read_text(encoding="utf-8"))
    for lang in ("en", "pt-BR"):
        tr = json.loads((COMPONENT / "translations" / f"{lang}.json").read_text(encoding="utf-8"))
        assert tr.keys() == strings.keys()
        for service, spec_ in services.items():
            assert set(tr["services"][service]["fields"]) == set(spec_["fields"]), (lang, service)
        for name, options in (("priority", payload.PRIORITIES), ("style", payload.STYLES), ("sound", payload.SOUNDS), ("animation", payload.ANIMATIONS)):
            assert set(tr["selector"][name]["options"]) == set(options), (lang, name)


def test_manifesto_e_hacs():
    manifest = json.loads((COMPONENT / "manifest.json").read_text(encoding="utf-8"))
    for key in ("domain", "name", "codeowners", "documentation", "iot_class", "version", "config_flow"):
        assert key in manifest, key
    assert manifest["domain"] == COMPONENT.name
    hacs = json.loads((ROOT / "hacs.json").read_text(encoding="utf-8"))
    assert hacs["name"]


def test_python_valido():
    for file in COMPONENT.glob("*.py"):
        ast.parse(file.read_text(encoding="utf-8"), filename=str(file))


# ---------------------------------------------------------------- pareamento (sem Home Assistant)

spec_p = importlib.util.spec_from_file_location("pairing", COMPONENT / "pairing.py")
pairing = importlib.util.module_from_spec(spec_p)
spec_p.loader.exec_module(pairing)


class Clock:
    def __init__(self) -> None:
        self.t = 1000.0

    def __call__(self) -> float:
        return self.t


def test_codigo_de_uso_unico_e_tolerante():
    codes = pairing.PairingCodes(ttl=600, max_failures=5, clock=Clock())
    code = codes.issue()
    assert len(code) == 8 and set(code) <= set(pairing.ALPHABET)
    typed = pairing.display(code).lower().replace("-", " - ")
    assert codes.check(typed) == "ok"
    assert codes.check(code) == "invalid", "não vale duas vezes"


def test_codigo_expira():
    clock = Clock()
    codes = pairing.PairingCodes(ttl=600, max_failures=5, clock=clock)
    code = codes.issue()
    clock.t += 601
    assert codes.check(code) == "expired"
    assert not codes.active


def test_codigo_trava_apos_erros():
    codes = pairing.PairingCodes(ttl=600, max_failures=3, clock=Clock())
    code = codes.issue()
    assert codes.check("AAAAAAAA") == "invalid"
    assert codes.check("BBBBBBBB") == "invalid"
    assert codes.check("CCCCCCCC") == "locked"
    assert codes.check(code) == "invalid", "depois de travar, nem o certo vale"


def test_novo_codigo_substitui_o_anterior():
    codes = pairing.PairingCodes(ttl=600, max_failures=5, clock=Clock())
    first = codes.issue()
    second = codes.issue()
    if first != second:
        assert codes.check(first) == "invalid", "o código antigo deixa de valer"
    assert codes.check(second) == "ok"


def test_limite_por_endereco():
    clock = Clock()
    limiter = pairing.RateLimiter(attempts=3, window=60, clock=clock)
    assert all(limiter.allow("10.0.0.5") for _ in range(3))
    assert not limiter.allow("10.0.0.5")
    assert limiter.allow("10.0.0.6"), "outro endereço não é afetado"
    clock.t += 61
    assert limiter.allow("10.0.0.5")
