package com.jerryteam.displayj.label

import android.content.Context
import com.google.android.gms.ads.identifier.AdvertisingIdClient
import com.google.android.gms.common.GooglePlayServicesNotAvailableException
import com.google.android.gms.common.GooglePlayServicesRepairableException
import com.jerryteam.displayj.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads the device's Google Advertising ID (GAID) through Play Services.
 * [AdvertisingIdClient.getAdvertisingIdInfo] blocks and must not run on the
 * main thread, so [fetch] wraps it on [Dispatchers.IO].
 */
object GaidProvider {

    sealed class Result {
        data class Success(val gaid: String) : Result()
        data class Failure(val message: String) : Result()
    }

    suspend fun fetch(context: Context): Result = withContext(Dispatchers.IO) {
        fetchBlocking(context)
    }

    fun fetchBlocking(context: Context): Result {
        return try {
            val info = AdvertisingIdClient.getAdvertisingIdInfo(context.applicationContext)
            val id = info.id
            if (id.isNullOrBlank()) {
                Result.Failure(context.getString(R.string.displayj_gaid_empty))
            } else {
                Result.Success(id)
            }
        } catch (_: GooglePlayServicesNotAvailableException) {
            Result.Failure(context.getString(R.string.displayj_gaid_gms_missing))
        } catch (_: GooglePlayServicesRepairableException) {
            Result.Failure(context.getString(R.string.displayj_gaid_gms_repairable))
        } catch (e: IOException) {
            Result.Failure(context.getString(R.string.displayj_gaid_failed, e.message ?: ""))
        } catch (e: SecurityException) {
            Result.Failure(context.getString(R.string.displayj_gaid_failed, e.message ?: "SecurityException"))
        } catch (e: IllegalStateException) {
            Result.Failure(context.getString(R.string.displayj_gaid_failed, e.message ?: ""))
        } catch (e: Exception) {
            Result.Failure(context.getString(R.string.displayj_gaid_failed, e.message ?: e.javaClass.simpleName))
        }
    }
}
