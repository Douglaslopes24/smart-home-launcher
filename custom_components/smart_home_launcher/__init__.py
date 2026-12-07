"""Smart Home Launcher: alertas do Home Assistant na tela da central Android."""

from __future__ import annotations

import uuid

import voluptuous as vol

from homeassistant.config_entries import ConfigEntry
from homeassistant.const import Platform
from homeassistant.core import HomeAssistant, ServiceCall
from homeassistant.exceptions import ServiceValidationError
from homeassistant.helpers import config_validation as cv
from homeassistant.helpers.dispatcher import async_dispatcher_send

from .const import DOMAIN, EVENT_ALERT, SERVICE_CLEAR_ALERT, SERVICE_SEND_ALERT, SIGNAL_ALERT
from .payload import AlertError, normalize_alert, normalize_clear

PLATFORMS = [Platform.EVENT]

# Estrutura básica; os valores são conferidos em payload.py (com mensagens em português).
SEND_SCHEMA = vol.Schema(
    {
        vol.Optional("id"): cv.string,
        vol.Optional("title"): cv.string,
        vol.Optional("message"): cv.string,
        vol.Optional("icon"): cv.string,
        vol.Optional("image"): cv.string,
        vol.Optional("camera"): cv.string,
        vol.Optional("sound"): cv.string,
        vol.Optional("priority"): cv.string,
        vol.Optional("duration"): vol.Coerce(float),
        vol.Optional("style"): cv.string,
        vol.Optional("animation"): cv.string,
        vol.Optional("color"): cv.string,
        vol.Optional("actions"): vol.All(cv.ensure_list, [dict]),
        vol.Optional("open"): cv.string,
        vol.Optional("tag"): cv.string,
        vol.Optional("targets"): vol.Any(cv.string, [cv.string]),
    }
)

CLEAR_SCHEMA = vol.Schema(
    {
        vol.Optional("tag"): cv.string,
        vol.Optional("id"): cv.string,
        vol.Optional("targets"): vol.Any(cv.string, [cv.string]),
    }
)


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Registra os serviços e a entidade de evento."""

    def deliver(event_type: str, payload: dict) -> None:
        # Os dois caminhos: a entidade (qualquer usuário do app consegue acompanhar) e o
        # evento no barramento (para quem já usa o app sem a integração). O app junta pelo id.
        async_dispatcher_send(hass, SIGNAL_ALERT, event_type, payload)
        hass.bus.async_fire(EVENT_ALERT, payload)

    async def send_alert(call: ServiceCall) -> None:
        try:
            payload = normalize_alert(dict(call.data), lambda: uuid.uuid4().hex)
        except AlertError as err:
            raise ServiceValidationError(str(err)) from err
        deliver("alert", payload)

    async def clear_alert(call: ServiceCall) -> None:
        try:
            payload = normalize_clear(dict(call.data))
        except AlertError as err:
            raise ServiceValidationError(str(err)) from err
        deliver("clear", payload)

    hass.services.async_register(DOMAIN, SERVICE_SEND_ALERT, send_alert, schema=SEND_SCHEMA)
    hass.services.async_register(DOMAIN, SERVICE_CLEAR_ALERT, clear_alert, schema=CLEAR_SCHEMA)
    await hass.config_entries.async_forward_entry_setups(entry, PLATFORMS)
    return True


async def async_unload_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Remove a entidade e os serviços."""
    unloaded = await hass.config_entries.async_unload_platforms(entry, PLATFORMS)
    if unloaded:
        hass.services.async_remove(DOMAIN, SERVICE_SEND_ALERT)
        hass.services.async_remove(DOMAIN, SERVICE_CLEAR_ALERT)
    return unloaded
