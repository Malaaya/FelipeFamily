package com.duoc.felipesfamily.repository

import android.content.Context
import com.duoc.felipesfamily.data.AppDatabase
import com.duoc.felipesfamily.data.NeedEntity
import com.duoc.felipesfamily.data.ProfileSummary
import com.duoc.felipesfamily.data.ProviderProfileEntity
import com.duoc.felipesfamily.data.ServiceEntity
import com.duoc.felipesfamily.data.UserEntity
import com.duoc.felipesfamily.network.RetrofitClient
import com.duoc.felipesfamily.network.ServiceCatalogDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdminRepository(context: Context) {
    private val database = AppDatabase.get(context)
    private val api = RetrofitClient.backendApi
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun allUsers(): List<UserEntity> = database.userDao().all()

    suspend fun providerCount(): Int = database.providerDao().count()

    suspend fun allProviderSummaries(): List<ProfileSummary> =
        database.providerDao().allSummaries()

    suspend fun allServices(): List<ServiceEntity> {
        syncScope.launch {
            runCatching { api.getServices() }
        }
        return database.serviceDao().all()
    }

    suspend fun needsForProducer(producerId: Long): List<NeedEntity> {
        syncScope.launch {
            runCatching { api.getNeedsByProducer(producerId) }
        }
        return database.needDao().byProducer(producerId)
    }

    suspend fun profilesForProvider(providerId: Long): List<ProviderProfileEntity> =
        database.providerDao().profiles(providerId)

    suspend fun deleteUser(userId: Long) {
        database.interestDao().deleteByProducer(userId)
        database.needDao().deleteByProducer(userId)
        database.interestDao().deleteByProvider(userId)
        database.providerDao().deleteByUser(userId)
        database.notificationDao().deleteByUser(userId)
        database.userDao().deleteById(userId)
        syncScope.launch {
            runCatching { api.deleteUser(userId) }
        }
    }

    suspend fun deleteNeed(needId: Long) {
        database.interestDao().deleteByNeed(needId)
        database.needDao().deleteById(needId)
    }

    suspend fun deleteProfile(profile: ProviderProfileEntity) {
        database.providerDao().delete(profile.id)
        if (database.providerDao().countByUser(profile.userId) == 0) {
            database.interestDao().deleteByProvider(profile.userId)
        }
    }

    suspend fun insertService(service: ServiceEntity): Long {
        val id = database.serviceDao().insert(service)
        syncScope.launch {
            runCatching {
                api.createService(
                    ServiceCatalogDto(
                        id = id,
                        nombre = service.name,
                        criterios = service.criteria,
                        radioKm = service.radiusKm
                    )
                )
            }
        }
        return id
    }
}
