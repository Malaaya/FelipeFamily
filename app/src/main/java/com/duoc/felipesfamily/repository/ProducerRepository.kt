package com.duoc.felipesfamily.repository

import android.content.Context
import android.util.Log
import com.duoc.felipesfamily.data.AppDatabase
import com.duoc.felipesfamily.data.InterestEntity
import com.duoc.felipesfamily.data.InterestStatus
import com.duoc.felipesfamily.data.NeedEntity
import com.duoc.felipesfamily.data.NotificationEntity
import com.duoc.felipesfamily.data.ProviderInfo
import com.duoc.felipesfamily.data.ServiceEntity
import com.duoc.felipesfamily.network.InterestRequestDto
import com.duoc.felipesfamily.network.NeedDto
import com.duoc.felipesfamily.network.RetrofitClient
import com.duoc.felipesfamily.util.ZoneCoords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProducerRepository(context: Context) {
    private val database = AppDatabase.get(context)
    private val api = RetrofitClient.xanoApi
    private val weatherApi = RetrofitClient.weatherApi
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun unseenNotifications(userId: Long): List<NotificationEntity> =
        database.notificationDao().unseen(userId)

    suspend fun markNotificationsSeen(userId: Long) =
        database.notificationDao().markAllSeen(userId)

    suspend fun needsForProducer(producerId: Long): List<NeedEntity> =
        database.needDao().byProducer(producerId)

    suspend fun syncNeeds(producerId: Long) = withContext(Dispatchers.IO) {
        val remoteNeeds = try {
            api.getNeedsByProducer(producerId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudieron sincronizar las necesidades del productor $producerId", e)
            return@withContext
        }

        remoteNeeds.forEach { dto ->
            val remoteId = dto.id
            if (remoteId == null) {
                Log.w(TAG, "Se omitió una necesidad remota sin id de Xano")
            } else {
                database.needDao().upsertByRemoteId(
                    remoteId,
                    NeedEntity(
                        producerId = dto.idProductor,
                        service = dto.servicio,
                        crop = dto.cultivo,
                        surfaceHa = dto.superficieHa,
                        zone = dto.zona,
                        period = dto.periodo,
                        product = dto.producto,
                        status = dto.estado
                    )
                )
            }
        }
    }

    suspend fun allServices(): List<ServiceEntity> {
        syncScope.launch {
            runCatching { api.getServices() }
        }
        return database.serviceDao().all()
    }

    suspend fun insertNeed(need: NeedEntity): NeedEntity {
        val localId = database.needDao().insert(need)
        val localNeed = need.copy(id = localId)
        val response = try {
            withContext(Dispatchers.IO) {
                api.createNeed(
                    NeedDto(
                        id = null,
                        idProductor = need.producerId,
                        servicio = need.service,
                        cultivo = need.crop,
                        superficieHa = need.surfaceHa,
                        zona = need.zone,
                        periodo = need.period,
                        producto = need.product,
                        estado = need.status
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo enviar la necesidad del productor ${need.producerId}", e)
            return localNeed
        }

        val remoteId = response.id ?: return localNeed
        return localNeed.copy(remoteId = remoteId).also {
            database.needDao().update(it)
        }
    }

    suspend fun allActiveProviders(): List<ProviderInfo> {
        syncScope.launch {
            runCatching { api.getActiveProviders() }
        }
        return database.providerDao().all()
    }

    suspend fun updateNeed(need: NeedEntity) =
        database.needDao().update(need)

    suspend fun sendInterest(needId: Long, providerId: Long) {
        database.interestDao().insert(InterestEntity(needId = needId, providerId = providerId))
        syncScope.launch {
            runCatching {
                api.sendInterest(
                    InterestRequestDto(
                        idNecesidad = needId,
                        idPrestador = providerId,
                        estado = InterestStatus.SENT
                    )
                )
            }
        }
    }

    suspend fun fetchZoneWeatherSummary(zone: String): String? {
        val point = ZoneCoords.of(zone) ?: return null
        return runCatching {
            val response = weatherApi.getCurrentWeather(point.latitude, point.longitude)
            val w = response.currentWeather ?: return null
            val flightOk = if (w.windspeed <= 20.0) "Viento apto para dron" else "Viento alto para vuelo"
            "Clima actual en $zone: ${w.temperature}°C · Viento ${w.windspeed} km/h ($flightOk)"
        }.getOrNull()
    }

    private companion object {
        const val TAG = "ProducerRepository"
    }
}