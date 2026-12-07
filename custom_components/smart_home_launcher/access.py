"""Usuário e tokens das centrais pareadas.

Um usuário "Smart Home Launcher" (sem poder de administrador) é criado uma vez; cada central
ganha um token de longa duração próprio, que some quando a central é excluída.
"""

from __future__ import annotations

from datetime import timedelta

from homeassistant.auth.const import GROUP_ID_USER
from homeassistant.auth.models import TOKEN_TYPE_LONG_LIVED_ACCESS_TOKEN, User
from homeassistant.config_entries import ConfigEntry
from homeassistant.core import HomeAssistant

from .const import CONF_USER_ID, USER_NAME

TOKEN_LIFETIME = timedelta(days=3650)


class AccessError(Exception):
    """A central não pode receber acesso agora; `reason` vai para o app."""

    def __init__(self, reason: str, message: str) -> None:
        super().__init__(message)
        self.reason = reason


async def ensure_user(hass: HomeAssistant, entry: ConfigEntry) -> User:
    """O usuário da integração (recriado se alguém o apagou)."""
    user_id = entry.data.get(CONF_USER_ID)
    user = await hass.auth.async_get_user(user_id) if user_id else None
    if user is not None and not user.is_active:
        # Desativado por um administrador: respeitar, em vez de criar outro por baixo dos panos.
        raise AccessError(
            "user_disabled",
            f"O usuário {USER_NAME} está desativado; reative-o em Configurações → Pessoas → Usuários",
        )
    if user is None:
        # O primeiro usuário comum de uma instalação vira dono: nunca deixar isso acontecer aqui.
        if not any(not u.system_generated for u in await hass.auth.async_get_users()):
            raise AccessError("not_onboarded", "Conclua a configuração inicial do Home Assistant antes de parear")
        # local_only=False: a central também pode conectar pelo endereço remoto.
        user = await hass.auth.async_create_user(USER_NAME, group_ids=[GROUP_ID_USER], local_only=False)
        hass.config_entries.async_update_entry(entry, data={**entry.data, CONF_USER_ID: user.id})
    return user


async def create_token(hass: HomeAssistant, user: User, name: str, device_id: str) -> tuple[str, str]:
    """Token de longa duração para uma central; devolve (token, id do token)."""
    refresh = await hass.auth.async_create_refresh_token(
        user,
        client_name=f"{USER_NAME} · {name} · {device_id[:8]}",
        token_type=TOKEN_TYPE_LONG_LIVED_ACCESS_TOKEN,
        access_token_expiration=TOKEN_LIFETIME,
    )
    return hass.auth.async_create_access_token(refresh), refresh.id


def revoke(hass: HomeAssistant, token_id: str | None) -> None:
    if not token_id:
        return
    token = hass.auth.async_get_refresh_token(token_id)
    if token is not None:
        hass.auth.async_remove_refresh_token(token)
