"""Constantes da integração Smart Home Launcher."""

DOMAIN = "smart_home_launcher"
INTEGRATION_VERSION = "0.2.0"

# Evento no barramento do Home Assistant (o app também o aceita sem a integração,
# mas, sem ela, o token configurado no app precisa ser de um administrador).
EVENT_ALERT = "smart_home_launcher_alert"

# Marca usada pelo app para reconhecer a entidade de evento desta integração.
SOURCE = "smart_home_launcher"

SIGNAL_ALERT = f"{DOMAIN}_alert"

SERVICE_SEND_ALERT = "send_alert"
SERVICE_CLEAR_ALERT = "clear_alert"

# Pareamento das centrais (a central troca um código de uso único por um token próprio).
PAIR_PATH = "/api/smart_home_launcher/pair"
CODE_TTL_SECONDS = 10 * 60
CODE_MAX_FAILURES = 5
RATE_LIMIT_ATTEMPTS = 10
RATE_LIMIT_WINDOW_SECONDS = 10 * 60

# Dados guardados na entrada de configuração.
CONF_USER_ID = "user_id"
CONF_CENTRALS = "centrals"

USER_NAME = "Smart Home Launcher"
DEVICE_PREFIX = "central_"

WS_INFO = f"{DOMAIN}/info"
WS_REGISTRY = f"{DOMAIN}/registry"
WS_SUBSCRIBE_ALERTS = f"{DOMAIN}/subscribe_alerts"
