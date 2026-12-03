package com.duoc.felipesfamily.network

import com.google.gson.annotations.SerializedName

/** DTOs para comunicación con la API de Xano. */
data class NeedDto(
    val id: Long? = null,
    @SerializedName("id_productor") val idProductor: Long,
    val servicio: String,
    val cultivo: String,
    @SerializedName("superficie_ha") val superficieHa: Double,
    val zona: String,
    val periodo: String,
    val producto: String,
    val estado: String
)

data class ProviderServiceDto(
    val id: Long? = null,
    @SerializedName("id_usuario") val idUsuario: Long,
    @SerializedName("nombre_visible") val nombreVisible: String,
    val servicios: String,
    @SerializedName("cobertura_km") val coberturaKm: Int,
    @SerializedName("capacidad_ha_dia") val capacidadHaDia: Int,
    @SerializedName("anos_experiencia") val anosExperiencia: Int,
    val disponibilidad: String,
    val activo: Boolean
)

data class ServiceCatalogDto(
    val id: Long? = null,
    val nombre: String,
    val criterios: String,
    @SerializedName("radio_km") val radioKm: Int
)

data class InterestRequestDto(
    @SerializedName("id_necesidad") val idNecesidad: Long,
    @SerializedName("id_prestador") val idPrestador: Long,
    val estado: String
)

data class InterestStatusUpdateDto(
    val estado: String
)

/** DTO de respuesta de la API externa Open-Meteo (clima actual para fumigación con dron). */
data class WeatherResponseDto(
    @SerializedName("current_weather") val currentWeather: CurrentWeatherDto?
)

data class CurrentWeatherDto(
    val temperature: Double,
    val windspeed: Double,
    val weathercode: Int
)