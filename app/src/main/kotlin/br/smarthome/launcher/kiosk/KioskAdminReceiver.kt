package br.smarthome.launcher.kiosk

import android.app.admin.DeviceAdminReceiver

/**
 * Administrador do aparelho, necessário para a central ser Device Owner (modo quiosque integral).
 * Não pede nenhuma política de administrador comum: o poder vem do provisionamento como Device Owner.
 */
class KioskAdminReceiver : DeviceAdminReceiver()
