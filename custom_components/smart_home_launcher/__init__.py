"""Smart Home Launcher: alertas e conexão própria com as centrais Android."""

from __future__ import annotations

import uuid

import voluptuous as vol

from homeassistant.config_entries import ConfigEntry
from homeassistant.const import Platform
from homeassistant.core import HomeAssistant, ServiceCall
from homeassistant.exceptions import ServiceValidationError
from homeassistant.helpers import config_validation as cv, device_registry as dr
from homeassistant.helpers.dispatcher import async_dispatcher_send

from . import websocket
from .access import revoke
from .const import (
    CODE_MAX_FAILURES,
    CODE_TTL_SECONDS,
    CONF_CENTRALS,
    CONF_USER_ID,
    DEVICE_PREFIX,
    DOMAIN,
    EVENT_ALERT,
    RATE_LIMIT_ATTEMPTS,
    RATE_LIMIT_WINDOW_SECONDS,
    SERVICE_CLEAR_ALERT,
    SERVICE_SEND_ALERT,
    SIGNAL_ALERT,
)
from .pair_view import PairView
from .pairing import PairingCodes, RateLimiter
from .payload import AlertError, normalize_alert, normalize_clear

PLATFORMS = [Platform.EVENT]
CONFIG_SCHEMA = cv.config_entry_only_config_schema(DOMAIN)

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


async def async_setup(hass: HomeAssistant, config: dict) -> bool:
    """Endpoint de pareamento e comandos de WebSocket (uma vez por Home Assistant)."""
    codes = PairingCodes(ttl=CODE_TTL_SECONDS, max_failures=CODE_MAX_FAILURES)
    limiter = RateLimiter(RATE_LIMIT_ATTEMPTS, RATE_LIMIT_WINDOW_SECONDS)
    hass.data[DOMAIN] = {"codes": codes, "limiter": limiter}
    hass.http.register_view(PairView(codes, limiter))
    websocket.async_register(hass)
    return True


async def async_setup_entry(hass: HomeAssistant, entry: ConfigEntry) -> bool:
    """Registra os serviços de alerta e a entidade de evento."""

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
    """Remove a entidade e os serviços (as centrais continuam pareadas)."""
    unloaded = await hass.config_entries.async_unload_platforms(entry, PLATFORMS)
    if unloaded:
        hass.services.async_remove(DOMAIN, SERVICE_SEND_ALERT)
        hass.services.async_remove(DOMAIN, SERVICE_CLEAR_ALERT)
    return unloaded


async def async_remove_config_entry_device(hass: HomeAssistant, entry: ConfigEntry, device: dr.DeviceEntry) -> bool:
    """Excluir uma central em Dispositivos cancela o acesso dela na hora."""
    ids = [i for (d, i) in device.identifiers if d == DOMAIN and i.startswith(DEVICE_PREFIX)]
    if not ids:
        return False  # o dispositivo do serviço de alertas não pode ser removido
    centrals = dict(entry.data.get(CONF_CENTRALS, {}))
    for ident in ids:
        central = centrals.pop(ident.removeprefix(DEVICE_PREFIX), None)
        if central:
            revoke(hass, central.get("token_id"))
    hass.config_entries.async_update_entry(entry, data={**entry.data, CONF_CENTRALS: centrals})
    return True


async def async_remove_entry(hass: HomeAssistant, entry: ConfigEntry) -> None:
    """Remover a integração cancela o acesso de todas as centrais e apaga o usuário dela."""
    for central in entry.data.get(CONF_CENTRALS, {}).values():
        revoke(hass, central.get("token_id"))
    user_id = entry.data.get(CONF_USER_ID)
    if user_id and (user := await hass.auth.async_get_user(user_id)) is not None:
        await hass.auth.async_remove_user(user)
