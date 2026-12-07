"""Endpoint de pareamento: a central troca o código de uso único por um token próprio."""

from __future__ import annotations

from datetime import UTC, datetime
from http import HTTPStatus
import logging

from aiohttp import web

from homeassistant.components.http import HomeAssistantView
from homeassistant.const import __version__ as HA_VERSION
from homeassistant.core import HomeAssistant
from homeassistant.helpers import device_registry as dr
from homeassistant.helpers.network import NoURLAvailableError, get_url

from .access import AccessError, create_token, ensure_user, revoke
from .const import CONF_CENTRALS, DEVICE_PREFIX, DOMAIN, INTEGRATION_VERSION, PAIR_PATH
from .pairing import PairingCodes, RateLimiter

_LOGGER = logging.getLogger(__name__)


def _url(hass: HomeAssistant, **kwargs) -> str | None:
    try:
        return get_url(hass, **kwargs)
    except NoURLAvailableError:
        return None


class PairView(HomeAssistantView):
    """POST {"code", "name", "device_id"} → {"token", "internal_url", "external_url", ...}."""

    url = PAIR_PATH
    name = "api:smart_home_launcher:pair"
    requires_auth = False  # a central ainda não tem token: o código de uso único faz esse papel

    def __init__(self, codes: PairingCodes, limiter: RateLimiter) -> None:
        self._codes = codes
        self._limiter = limiter

    async def post(self, request: web.Request) -> web.Response:
        hass: HomeAssistant = request.app["hass"]
        remote = request.remote or "?"
        if not self._limiter.allow(remote):
            return self.json_message("Tentativas demais; aguarde alguns minutos", HTTPStatus.TOO_MANY_REQUESTS)
        try:
            body = await request.json()
        except ValueError:
            return self.json_message("JSON inválido", HTTPStatus.BAD_REQUEST)
        code = str(body.get("code") or "")
        name = str(body.get("name") or "Central").strip()[:60] or "Central"
        device_id = str(body.get("device_id") or "").strip()[:64]
        if not code or len(device_id) < 8:
            return self.json_message("Informe o código e o identificador da central", HTTPStatus.BAD_REQUEST)

        entries = hass.config_entries.async_entries(DOMAIN)
        if not entries:
            # A view continua registrada depois que a integração é removida (o HA não desregistra).
            return self.json_message("Integração não configurada", HTTPStatus.NOT_FOUND)
        entry = entries[0]

        result = self._codes.check(code)
        if result != "ok":
            _LOGGER.warning("Pareamento recusado (%s) vindo de %s", result, remote)
            message = {
                "expired": "Código expirado: gere outro no Home Assistant",
                "locked": "Código cancelado após várias tentativas erradas: gere outro no Home Assistant",
            }.get(result, "Código incorreto ou sem pareamento em andamento")
            return self.json({"message": message, "reason": result}, HTTPStatus.FORBIDDEN)

        try:
            user = await ensure_user(hass, entry)
        except AccessError as err:
            return self.json({"message": str(err), "reason": err.reason}, HTTPStatus.CONFLICT)

        centrals = dict(entry.data.get(CONF_CENTRALS, {}))
        # A mesma central pareando de novo: o token antigo deixa de valer.
        if device_id in centrals:
            revoke(hass, centrals[device_id].get("token_id"))
        token, token_id = await create_token(hass, user, name, device_id)
        centrals[device_id] = {"name": name, "token_id": token_id, "paired_at": datetime.now(UTC).isoformat()}
        hass.config_entries.async_update_entry(entry, data={**entry.data, CONF_CENTRALS: centrals})

        dr.async_get(hass).async_get_or_create(
            config_entry_id=entry.entry_id,
            identifiers={(DOMAIN, DEVICE_PREFIX + device_id)},
            name=name,
            manufacturer="Smart Home Launcher",
            model="Central Android",
            sw_version=str(body.get("app_version") or "") or None,
        )
        _LOGGER.info("Central %s pareada", name)
        return self.json(
            {
                "token": token,
                "internal_url": _url(hass, allow_external=False, allow_cloud=False),
                "external_url": _url(hass, allow_internal=False, prefer_cloud=True),
                "location_name": hass.config.location_name,
                "ha_version": HA_VERSION,
                "integration_version": INTEGRATION_VERSION,
            }
        )
