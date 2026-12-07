"""Configuração dos testes da integração.

Os testes de test_integration.py rodam com qualquer Python (pytest + pyyaml). Os de test_ha.py
carregam a integração num Home Assistant de verdade e precisam do pacote
pytest-homeassistant-custom-component — sem ele, são ignorados.
"""

import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
# Importado já, a partir da raiz do repositório: o Home Assistant reaproveita este módulo em vez
# do custom_components de exemplo que o pacote de testes traz.
import custom_components  # noqa: E402,F401

try:
    import pytest_homeassistant_custom_component  # noqa: F401
except ImportError:
    collect_ignore = ["test_ha.py", "test_pairing_ha.py"]
else:
    pytest_plugins = ["pytest_homeassistant_custom_component"]
