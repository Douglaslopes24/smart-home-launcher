"""Comandos de WebSocket próprios da integração."""

from __future__ import annotations

from typing import Any

import voluptuous as vol

from homeassistant.components import websocket_api
from homeassistant.auth.models import User
from homeassistant.core import Event, HomeAssistant, callback
from homeassistant.helpers import area_registry as ar, device_registry as dr, entity_registry as er

from .const import CONF_USER_ID, DOMAIN, EVENT_ALERT, INTEGRATION_VERSION, WS_INFO, WS_REGISTRY, WS_SUBSCRIBE_ALERTS


def _integration_user_id(hass: HomeAssistant) -> str | None:
    entries = hass.config_entries.async_entries(DOMAIN)
    return entries[0].data.get(CONF_USER_ID) if entries else None


def _allowed(hass: HomeAssistant, user: User) -> bool:
    return user.is_admin or user.id == _integration_user_id(hass)


@callback
def async_register(hass: HomeAssistant) -> None:
    websocket_api.async_register_command(hass, ws_info)
    websocket_api.async_register_command(hass, ws_registry)
    websocket_api.async_register_command(hass, ws_subscribe_alerts)


@websocket_api.websocket_command({vol.Required("type"): WS_INFO})
@callback
def ws_info(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Versão da integração e se quem pergunta é uma central pareada."""
    connection.send_result(
        msg["id"],
        {"version": INTEGRATION_VERSION, "paired": connection.user.id == _integration_user_id(hass)},
    )


@websocket_api.websocket_command({vol.Required("type"): WS_REGISTRY})
@callback
def ws_registry(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Áreas, dispositivos e entidades para as centrais pareadas (que não são administradoras).

    Só o necessário para organizar os widgets por cômodo — nada de configuração.
    """
    if not _allowed(hass, connection.user):
        connection.send_error(msg["id"], websocket_api.ERR_UNAUTHORIZED, "Só para centrais pareadas ou administradores")
        return
    areas = [{"area_id": a.id, "name": a.name, "icon": a.icon} for a in ar.async_get(hass).async_list_areas()]
    devices = [
        {
            "id": d.id,
            "name": d.name,
            "name_by_user": d.name_by_user,
            "area_id": d.area_id,
            "manufacturer": d.manufacturer,
            "model": d.model,
        }
        for d in dr.async_get(hass).devices.values()
    ]
    entities = [
        {
            "entity_id": e.entity_id,
            "name": e.name,
            "original_name": e.original_name,
            "device_id": e.device_id,
            "area_id": e.area_id,
            "platform": e.platform,
            "hidden_by": e.hidden_by,
            "disabled_by": e.disabled_by,
            "entity_category": e.entity_category,
        }
        for e in er.async_get(hass).entities.values()
    ]
    connection.send_result(msg["id"], {"areas": areas, "devices": devices, "entities": entities})


@websocket_api.websocket_command({vol.Required("type"): WS_SUBSCRIBE_ALERTS})
@callback
def ws_subscribe_alerts(hass: HomeAssistant, connection: websocket_api.ActiveConnection, msg: dict[str, Any]) -> None:
    """Alertas em tempo real para a central pareada.

    O `subscribe_events` do Home Assistant só aceita eventos personalizados de administradores;
    este comando entrega o mesmo formato (`event_type`, `data`) ao usuário da integração.
    Cancela-se com `unsubscribe_events`, como qualquer assinatura.
    """
    if not _allowed(hass, connection.user):
        connection.send_error(msg["id"], websocket_api.ERR_UNAUTHORIZED, "Só para centrais pareadas ou administradores")
        return

    @callback
    def forward(event: Event) -> None:
        connection.send_message(
            websocket_api.event_message(
                msg["id"],
                {"event_type": event.event_type, "data": event.data, "time_fired": event.time_fired.isoformat()},
            )
        )

    connection.subscriptions[msg["id"]] = hass.bus.async_listen(EVENT_ALERT, forward)
    connection.send_result(msg["id"])
