"""Constantes da integração Smart Home Launcher."""

DOMAIN = "smart_home_launcher"

# Evento no barramento do Home Assistant (o app também o aceita sem a integração,
# mas, sem ela, o token configurado no app precisa ser de um administrador).
EVENT_ALERT = "smart_home_launcher_alert"

# Marca usada pelo app para reconhecer a entidade de evento desta integração.
SOURCE = "smart_home_launcher"

SIGNAL_ALERT = f"{DOMAIN}_alert"

SERVICE_SEND_ALERT = "send_alert"
SERVICE_CLEAR_ALERT = "clear_alert"
