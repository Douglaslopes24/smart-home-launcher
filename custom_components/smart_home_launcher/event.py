"""Entidade de evento com os alertas (o app acompanha as mudanças de estado dela)."""

from __future__ import annotations

from homeassistant.components.event import EventEntity
from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant, callback
from homeassistant.helpers.dispatcher import async_dispatcher_connect
from homeassistant.helpers.entity_platform import AddEntitiesCallback

from .const import DOMAIN, SIGNAL_ALERT


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry, async_add_entities: AddEntitiesCallback) -> None:
    async_add_entities([LauncherAlertEvent(entry)])


class LauncherAlertEvent(EventEntity):
    """Cada alerta enviado vira um evento "alert" (ou "clear") com os dados como atributos."""

    _attr_has_entity_name = True
    _attr_translation_key = "alerts"
    _attr_event_types = ["alert", "clear"]
    _attr_icon = "mdi:bell-ring"

    def __init__(self, entry: ConfigEntry) -> None:
        self._attr_unique_id = f"{entry.entry_id}_alerts"
        self._attr_device_info = {
            "identifiers": {(DOMAIN, entry.entry_id)},
            "name": "Smart Home Launcher",
            "manufacturer": "Smart Home Launcher",
            "entry_type": "service",
        }

    async def async_added_to_hass(self) -> None:
        self.async_on_remove(async_dispatcher_connect(self.hass, SIGNAL_ALERT, self._handle))

    @callback
    def _handle(self, event_type: str, payload: dict) -> None:
        self._trigger_event(event_type, payload)
        self.async_write_ha_state()
