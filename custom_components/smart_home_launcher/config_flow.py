"""Configuração pela interface: adicionar a integração e parear centrais."""

from __future__ import annotations

from typing import Any

import voluptuous as vol

from homeassistant.config_entries import ConfigEntry, ConfigFlow, ConfigFlowResult, OptionsFlow
from homeassistant.core import callback

from .const import CONF_CENTRALS, CODE_TTL_SECONDS, DOMAIN
from .pairing import display


class SmartHomeLauncherConfigFlow(ConfigFlow, domain=DOMAIN):
    VERSION = 1

    async def async_step_user(self, user_input: dict[str, Any] | None = None) -> ConfigFlowResult:
        await self.async_set_unique_id(DOMAIN)
        self._abort_if_unique_id_configured()
        if user_input is not None:
            return self.async_create_entry(title="Smart Home Launcher", data={})
        return self.async_show_form(step_id="user")

    @staticmethod
    @callback
    def async_get_options_flow(config_entry: ConfigEntry) -> OptionsFlow:
        return PairingOptionsFlow()


class PairingOptionsFlow(OptionsFlow):
    """"Configurar" mostra um código de pareamento novo, válido por alguns minutos."""

    async def async_step_init(self, user_input: dict[str, Any] | None = None) -> ConfigFlowResult:
        if user_input is not None:
            return self.async_create_entry(data=dict(self.config_entry.options))
        codes = self.hass.data[DOMAIN]["codes"]
        code = codes.issue()
        centrals = self.config_entry.data.get(CONF_CENTRALS, {})
        listed = "\n".join(f"- {c['name']}" for c in centrals.values()) or "- (nenhuma ainda)"
        return self.async_show_form(
            step_id="init",
            data_schema=vol.Schema({}),
            description_placeholders={
                "code": display(code),
                "minutes": str(CODE_TTL_SECONDS // 60),
                "centrals": listed,
            },
        )
