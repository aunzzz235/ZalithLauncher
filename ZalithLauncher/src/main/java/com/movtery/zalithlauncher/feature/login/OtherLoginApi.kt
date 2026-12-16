package com.movtery.zalithlauncher.feature.login

import android.content.Context
import com.google.gson.Gson
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.feature.log.Logging
import com.movtery.zalithlauncher.utils.path.UrlManager
import com.movtery.zalithlauncher.utils.path.UrlManager.Companion.createRequestBuilder
import com.movtery.zalithlauncher.utils.stringutils.StringUtilsKt
import net.kdt.pojavlaunch.Tools
import net.kdt.pojavlaunch.value.MinecraftAccount
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.Objects
import java.util.UUID

object OtherLoginApi {
    private var client: OkHttpClient = UrlManager.createOkHttpClient()
    private var baseUrl: String? = null

    fun setBaseUrl(baseUrl: String) {
        var url = baseUrl
        if (baseUrl.endsWith("/")) {
            url = baseUrl.substring(0, baseUrl.length - 1)
        }
        this.baseUrl = url
    }

    @Throws(IOException::class)
    fun login(context: Context, userName: String?, password: String?, listener: Listener) {
        if (Objects.isNull(baseUrl)) {
            listener.onFailed(context.getString(R.string.other_login_baseurl_not_set))
            return
        }
        val agent = AuthRequest.Agent().apply {
            this.name = "Minecraft"
            this.version = 1
        }
        val authRequest = AuthRequest().apply {
            this.username = userName
            this.password = password
            this.agent = agent
            this.requestUser = true
            this.clientToken = UUID.randomUUID().toString().lowercase()
        }
        val data = Gson().toJson(authRequest)
        callLogin(data, "/authserver/authenticate", listener)
    }

    @Throws(IOException::class)
    fun refresh(context: Context, account: MinecraftAccount, select: Boolean, listener: Listener) {
        if (Objects.isNull(baseUrl)) {
            listener.onFailed(context.getString(R.string.other_login_baseurl_not_set))
            return
        }
        val refresh = Refresh().apply {
            this.clientToken = account.clientToken
            this.accessToken = account.accessToken
        }
        if (select) {
            val selectedProfile = Refresh.SelectedProfile().apply {
                this.name = account.username
                this.id = account.profileId
            }
            refresh.selectedProfile = selectedProfile
        }
        val data = Gson().toJson(refresh)
        callLogin(data, "/authserver/refresh", listener)
    }

    private fun callLogin(data: String, url: String, listener: Listener) {
        val root = baseUrl ?: run { listener.onFailed("Authentication server missing."); return }
        val endpoint = if (root.equals("https://authserver.ely.by/api/authlib-injector", true) || root.equals("https://account.ely.by/api/authlib-injector", true))
            "https://authserver.ely.by/auth/" + url.substringAfterLast('/')
        else root + url
        if (!endpoint.startsWith("https://", ignoreCase = true)) {
            listener.onFailed("Authentication requires HTTPS.")
            return
        }
        val body = data.toRequestBody("application/json".toMediaTypeOrNull())
        // Do not forward passwords or refresh tokens to a redirected host.
        val secureClient = client.newBuilder().followRedirects(false).followSslRedirects(false).build()
        val call = secureClient.newCall(createRequestBuilder(endpoint, body).build())

        call.execute().use { response ->
            val res = response.body?.string()
            if (response.code == 200) {
                val result = runCatching { Gson().fromJson(res, AuthResult::class.java) }.getOrNull()
                if (result == null || result.accessToken.isNullOrEmpty()) listener.onFailed("Invalid authentication response.")
                else listener.onSuccess(result)
            } else {
                var errorMessage: String = "Authentication server returned an error."
                runCatching parseMessage@{
                    if (res.isNullOrEmpty()) return@parseMessage

                    val jsonObject = JSONObject(res)
                    errorMessage = if (jsonObject.has("errorMessage")) {
                        jsonObject.getString("errorMessage")
                    } else if (jsonObject.has("message")) {
                        jsonObject.getString("message")
                    } else {
                        Logging.e("Other Login", "The error message returned by the server could not be retrieved.")
                        return@parseMessage
                    }

                    if (errorMessage.contains("\\u"))
                        errorMessage = StringUtilsKt.decodeUnicode(errorMessage.replace("\\\\u", "\\u"))
                }.onFailure { e -> Logging.e("Other Login", Tools.printToString(e)) }
                val guidance = when {
                    errorMessage.contains("two factor", true) -> "Enter your authenticator code in the 2FA field and try again."
                    response.code == 401 || response.code == 403 -> "Credentials or authentication code rejected. Check your account."
                    response.code == 429 -> "Too many attempts. Try again later."
                    response.code in 500..599 -> "Authentication server unavailable. Try again later."
                    response.code in 300..399 -> "Unexpected server redirect. No credentials were forwarded."
                    else -> errorMessage.take(200)
                }
                listener.onFailed("(${response.code}) $guidance")
            }
        }
    }

    fun getServeInfo(context: Context, url: String): String? {
        val call = client.newCall(createRequestBuilder(url).get().build())
        runCatching {
            call.execute().use { response ->
                val res = response.body?.string()
                if (response.code == 200) return res
            }
        }.onFailure { e -> Tools.showError(context, e) }
        return null
    }

    interface Listener {
        fun onSuccess(authResult: AuthResult)
        fun onFailed(error: String)
    }
}