package com.moneole.hub.data.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import kotlinx.serialization.json.JsonObject
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

object EdConfig {
    const val BASE_URL = "https://api.ecoledirecte.com/"
    /** Version du client web EcoleDirecte envoyée en paramètre "v". */
    const val API_VERSION = "4.75.0"
    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    const val FORGOT_PASSWORD_URL = "https://www.ecoledirecte.com/"
}

/** Corps au format attendu par EcoleDirecte : `data={...json...}`. */
fun edBody(json: JsonObject = JsonObject(emptyMap())): RequestBody =
    ("data=$json").toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType())

/**
 * Endpoints réels de l'API EcoleDirecte (v3). Le token est ajouté dans l'en-tête X-Token
 * par [EdInterceptor].
 */
interface EcoleDirecteApi {

    @GET("v3/login.awp")
    suspend fun gtk(
        @Query("gtk") gtk: Int = 1,
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/login.awp")
    suspend fun login(
        @Header("X-Gtk") gtk: String?,
        @Header("2FA-Token") twoFaToken: String?,
        @Body body: RequestBody,
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/connexion/doubleauth.awp")
    suspend fun doubleAuth(
        @Query("verbe") verbe: String,
        @Header("2FA-Token") twoFaToken: String?,
        @Body body: RequestBody,
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/eleves/{id}/notes.awp")
    suspend fun notes(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/Eleves/{id}/cahierdetexte.awp")
    suspend fun homeworkSummary(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/Eleves/{id}/cahierdetexte/{date}.awp")
    suspend fun homeworkOfDay(
        @Path("id") id: Int,
        @Path("date") date: String,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @PUT("v3/Eleves/{id}/cahierdetexte.awp")
    suspend fun setHomeworkDone(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "put",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/E/{id}/emploidutemps.awp")
    suspend fun timetable(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    /** Absences, retards, sanctions et encouragements. */
    @POST("v3/eleves/{id}/viescolaire.awp")
    suspend fun vieScolaire(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/eleves/{id}/messages.awp")
    suspend fun messages(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("force") force: String = "false",
        @Query("typeRecuperation") type: String = "received",
        @Query("idClasseur") classeur: Int = 0,
        @Query("orderBy") orderBy: String = "date",
        @Query("order") order: String = "desc",
        @Query("query") query: String = "",
        @Query("onlyRead") onlyRead: String = "",
        @Query("page") page: Int = 0,
        @Query("itemsPerPage") itemsPerPage: Int = 100,
        @Query("getAll") getAll: Int = 0,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/eleves/{id}/messages/{messageId}.awp")
    suspend fun message(
        @Path("id") id: Int,
        @Path("messageId") messageId: Long,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("mode") mode: String = "destinataire",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @POST("v3/eleves/{id}/timeline.awp")
    suspend fun timeline(
        @Path("id") id: Int,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>

    @Streaming
    @POST("v3/telechargement.awp")
    suspend fun download(
        @Query("fichierId") fileId: Long,
        @Query("leTypeDeFichier") fileType: String,
        @Query("anneeMessages") schoolYear: String?,
        @Body body: RequestBody,
        @Query("verbe") verbe: String = "get",
        @Query("v") v: String = EdConfig.API_VERSION,
    ): Response<ResponseBody>
}
