"""Pareamento de uma central num Home Assistant de verdade."""

from __future__ import annotations

from http import HTTPStatus

import pytest
from homeassistant.core import HomeAssistant
from homeassistant.helpers import area_registry as ar, device_registry as dr
from pytest_homeassistant_custom_component.common import MockConfigEntry

DOMAIN = "smart_home_launcher"
PAIR = "/api/smart_home_launcher/pair"


@pytest.fixture(autouse=True)
def auto_enable_custom_integrations(enable_custom_integrations, hass_owner_user):
    """Toda instalação de verdade já tem um dono (criado na configuração inicial)."""
    yield


async def setup(hass: HomeAssistant) -> MockConfigEntry:
    entry = MockConfigEntry(domain=DOMAIN, data={}, unique_id=DOMAIN)
    entry.add_to_hass(hass)
    assert await hass.config_entries.async_setup(entry.entry_id)
    await hass.async_block_till_done()
    return entry


async def new_code(hass: HomeAssistant, entry: MockConfigEntry) -> str:
    """O código que aparece em Configurar (fluxo de opções)."""
    result = await hass.config_entries.options.async_init(entry.entry_id)
    assert result["type"] == "form"
    return result["description_placeholders"]["code"]


async def pair(client, code: str, device_id: str = "aparelho-0001", name: str = "Painel da Sala"):
    return await client.post(PAIR, json={"code": code, "name": name, "device_id": device_id, "app_version": "0.1.0"})


async def test_pareamento_completo(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    code = await new_code(hass, entry)

    resp = await pair(client, code.lower())
    assert resp.status == HTTPStatus.OK
    data = await resp.json()
    token = data["token"]
    assert data["integration_version"]

    refresh = hass.auth.async_validate_access_token(token)
    assert refresh is not None, "o token funciona"
    assert refresh.user.name == "Smart Home Launcher"
    assert not refresh.user.is_admin, "menor privilégio: não é administrador"

    device = dr.async_get(hass).async_get_device(identifiers={(DOMAIN, "central_aparelho-0001")})
    assert device is not None and device.name == "Painel da Sala"
    assert "aparelho-0001" in entry.data["centrals"]

    again = await pair(client, code)
    assert again.status == HTTPStatus.FORBIDDEN, "o código é de uso único"


async def test_codigo_errado_e_sem_pareamento(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    resp = await pair(client, "ABCD-2345")
    assert resp.status == HTTPStatus.FORBIDDEN, "sem código gerado, nada é aceito"
    await new_code(hass, entry)
    resp = await pair(client, "ZZZZ-ZZZZ")
    assert resp.status == HTTPStatus.FORBIDDEN
    assert (await resp.json())["reason"] == "invalid"
    bad = await client.post(PAIR, json={"code": "x"})
    assert bad.status == HTTPStatus.BAD_REQUEST


async def test_limite_de_tentativas(hass: HomeAssistant, hass_client_no_auth) -> None:
    await setup(hass)
    client = await hass_client_no_auth()
    statuses = [(await pair(client, "ZZZZ-ZZZZ")).status for _ in range(12)]
    assert HTTPStatus.TOO_MANY_REQUESTS in statuses


async def test_registro_para_a_central(hass: HomeAssistant, hass_client_no_auth, hass_ws_client, hass_read_only_access_token) -> None:
    entry = await setup(hass)
    ar.async_get(hass).async_create("Sala")
    client = await hass_client_no_auth()
    token = (await (await pair(client, await new_code(hass, entry))).json())["token"]

    ws = await hass_ws_client(hass, access_token=token)
    await ws.send_json({"id": 1, "type": "smart_home_launcher/registry"})
    msg = await ws.receive_json()
    assert msg["success"], msg
    assert "Sala" in [a["name"] for a in msg["result"]["areas"]]

    await ws.send_json({"id": 2, "type": "smart_home_launcher/info"})
    info = await ws.receive_json()
    assert info["result"]["paired"] is True

    other = await hass_ws_client(hass, access_token=hass_read_only_access_token)
    await other.send_json({"id": 1, "type": "smart_home_launcher/registry"})
    denied = await other.receive_json()
    assert not denied["success"] and denied["error"]["code"] == "unauthorized"


async def test_excluir_a_central_cancela_o_acesso(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    token = (await (await pair(client, await new_code(hass, entry))).json())["token"]
    device = dr.async_get(hass).async_get_device(identifiers={(DOMAIN, "central_aparelho-0001")})

    from custom_components.smart_home_launcher import async_remove_config_entry_device

    assert await async_remove_config_entry_device(hass, entry, device)
    assert hass.auth.async_validate_access_token(token) is None
    assert entry.data["centrals"] == {}


async def test_parear_de_novo_troca_o_token(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    first = (await (await pair(client, await new_code(hass, entry))).json())["token"]
    second = (await (await pair(client, await new_code(hass, entry))).json())["token"]
    assert hass.auth.async_validate_access_token(first) is None, "o token antigo deixa de valer"
    assert hass.auth.async_validate_access_token(second) is not None


async def test_remover_a_integracao_apaga_usuario(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    token = (await (await pair(client, await new_code(hass, entry))).json())["token"]
    user_id = entry.data["user_id"]
    assert await hass.config_entries.async_remove(entry.entry_id)
    await hass.async_block_till_done()
    assert hass.auth.async_validate_access_token(token) is None
    assert await hass.auth.async_get_user(user_id) is None


async def test_usuario_desativado_e_respeitado(hass: HomeAssistant, hass_client_no_auth) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    await pair(client, await new_code(hass, entry))
    user = await hass.auth.async_get_user(entry.data["user_id"])
    await hass.auth.async_deactivate_user(user)
    resp = await pair(client, await new_code(hass, entry), device_id="aparelho-0002")
    assert resp.status == HTTPStatus.CONFLICT
    assert (await resp.json())["reason"] == "user_disabled"
    assert len([u for u in await hass.auth.async_get_users() if u.name == "Smart Home Launcher"]) == 1


async def test_alertas_em_tempo_real_para_a_central(hass: HomeAssistant, hass_client_no_auth, hass_ws_client) -> None:
    entry = await setup(hass)
    client = await hass_client_no_auth()
    token = (await (await pair(client, await new_code(hass, entry))).json())["token"]
    ws = await hass_ws_client(hass, access_token=token)

    # O caminho padrão é negado a quem não é administrador...
    await ws.send_json({"id": 1, "type": "subscribe_events", "event_type": "smart_home_launcher_alert"})
    assert not (await ws.receive_json())["success"]

    # ...e o comando da integração entrega os alertas.
    await ws.send_json({"id": 2, "type": "smart_home_launcher/subscribe_alerts"})
    assert (await ws.receive_json())["success"]
    await hass.services.async_call(DOMAIN, "send_alert", {"title": "Porta aberta", "message": "Garagem"}, blocking=True)
    msg = await ws.receive_json()
    assert msg["type"] == "event" and msg["id"] == 2
    assert msg["event"]["data"]["title"] == "Porta aberta"

    await ws.send_json({"id": 3, "type": "unsubscribe_events", "subscription": 2})
    assert (await ws.receive_json())["success"]
