"""A integração carregada num Home Assistant de verdade (pytest-homeassistant-custom-component)."""

from __future__ import annotations

import pytest
from homeassistant import config_entries
from homeassistant.core import HomeAssistant
from homeassistant.data_entry_flow import FlowResultType
from homeassistant.exceptions import ServiceValidationError
from pytest_homeassistant_custom_component.common import MockConfigEntry, async_capture_events

DOMAIN = "smart_home_launcher"


@pytest.fixture(autouse=True)
def auto_enable_custom_integrations(enable_custom_integrations):
    yield


async def setup(hass: HomeAssistant) -> MockConfigEntry:
    entry = MockConfigEntry(domain=DOMAIN, data={}, unique_id=DOMAIN)
    entry.add_to_hass(hass)
    assert await hass.config_entries.async_setup(entry.entry_id)
    await hass.async_block_till_done()
    return entry


def alert_entity(hass: HomeAssistant):
    states = [s for s in hass.states.async_all("event") if s.entity_id.startswith("event.smart_home_launcher")]
    assert len(states) == 1, [s.entity_id for s in hass.states.async_all()]
    return states[0]


async def test_enviar_chega_pelos_dois_caminhos(hass: HomeAssistant) -> None:
    await setup(hass)
    events = async_capture_events(hass, "smart_home_launcher_alert")
    await hass.services.async_call(
        DOMAIN, "send_alert",
        {"title": "Porta aberta", "priority": "high", "actions": [{"title": "Trancar", "service": "lock.lock"}]},
        blocking=True,
    )
    await hass.async_block_till_done()

    assert len(events) == 1
    data = events[0].data
    assert data["title"] == "Porta aberta"
    assert data["priority"] == "high"
    assert data["source"] == "smart_home_launcher"

    state = alert_entity(hass)
    assert state.attributes["event_type"] == "alert"
    assert state.attributes["title"] == "Porta aberta"
    assert state.attributes["source"] == "smart_home_launcher"
    assert state.attributes["id"] == data["id"], "o app junta os dois caminhos pelo id"


async def test_dados_invalidos_explicam_o_erro(hass: HomeAssistant) -> None:
    await setup(hass)
    with pytest.raises(ServiceValidationError, match="title ou message"):
        await hass.services.async_call(DOMAIN, "send_alert", {"icon": "mdi:bell"}, blocking=True)
    with pytest.raises(ServiceValidationError, match="priority"):
        await hass.services.async_call(DOMAIN, "send_alert", {"title": "t", "priority": "muito alta"}, blocking=True)


async def test_apagar(hass: HomeAssistant) -> None:
    await setup(hass)
    events = async_capture_events(hass, "smart_home_launcher_alert")
    await hass.services.async_call(DOMAIN, "clear_alert", {"tag": "porta"}, blocking=True)
    await hass.async_block_till_done()
    assert events[0].data == {"clear": True, "source": "smart_home_launcher", "tag": "porta"}
    assert alert_entity(hass).attributes["event_type"] == "clear"


async def test_configuracao_pela_interface_e_unica(hass: HomeAssistant) -> None:
    result = await hass.config_entries.flow.async_init(DOMAIN, context={"source": config_entries.SOURCE_USER})
    assert result["type"] is FlowResultType.FORM
    result = await hass.config_entries.flow.async_configure(result["flow_id"], {})
    assert result["type"] is FlowResultType.CREATE_ENTRY
    await hass.async_block_till_done()
    again = await hass.config_entries.flow.async_init(DOMAIN, context={"source": config_entries.SOURCE_USER})
    assert again["type"] is FlowResultType.ABORT


async def test_descarregar_remove_servicos(hass: HomeAssistant) -> None:
    entry = await setup(hass)
    assert hass.services.has_service(DOMAIN, "send_alert")
    assert await hass.config_entries.async_unload(entry.entry_id)
    await hass.async_block_till_done()
    assert not hass.services.has_service(DOMAIN, "send_alert")
