package br.dev.erick.giro.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.net.toUri

/** Permissions, battery and manufacturer quirks that decide whether a long ride survives (RF57). */
class DeviceService(private val context: Context) {

    fun hasLocation(): Boolean = granted(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(Manifest.permission.POST_NOTIFICATIONS)

    fun ignoresBatteryOptimizations(): Boolean =
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    /** Sideloaded app: asking directly is allowed and saves the rider a trip through the settings. */
    @SuppressLint("BatteryLife")
    fun batteryOptimizationIntent(): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())

    fun appSettingsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())

    /** Extra steps some brands need so the recording is not killed with the screen off. */
    fun manufacturerTip(): String? = when (Build.MANUFACTURER.lowercase()) {
        "xiaomi", "redmi", "poco" ->
            "Na Xiaomi: Configurações > Apps > Giro > Economia de bateria > Sem restrições, e ative \"Início automático\"."
        "samsung" ->
            "Na Samsung: Configurações > Bateria > Limites de uso em segundo plano, e tire o Giro de \"Apps em suspensão\"."
        "motorola" ->
            "Na Motorola: Configurações > Apps > Giro > Bateria > Sem restrições."
        "huawei", "honor" ->
            "Na Huawei: Configurações > Bateria > Inicialização de apps > Giro > Gerenciar manualmente, tudo ligado."
        "oppo", "realme", "oneplus" ->
            "Na Oppo/Realme/OnePlus: Configurações > Bateria > Giro > Permitir atividade em segundo plano."
        "asus" ->
            "Na Asus: Gerenciador > Inicialização automática > libere o Giro."
        else -> null
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}
