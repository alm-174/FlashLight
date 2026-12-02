package com.example.flashlight.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext context: Context
) {

    //công cụ chuyên dùng để kiểm tra và theo dõi trạng thái kết nối mạng của điện thoại
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)

    fun isOnlineNow(): Boolean{
        // Lấy định danh đường mạng chính đang dùng
        val network = connectivityManager.activeNetwork ?: return false

        //kiem tra mạng có internet hay ko
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false

        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }


    val isOnline: Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                )
            }
            override fun onLost(network: Network) {
                trySend(false)
            }
        }

        trySend(isOnlineNow()) //  giá trị đầu tiên

        //Đăng ký với ConnectivityManager để bắt đầu nhận thông báo mỗi khi mạng biến động
        connectivityManager.registerDefaultNetworkCallback(callback)

        //Khi người dùng thoát màn hình hoặc ViewModel bị hủy (ngừng lắng nghe)
        awaitClose { connectivityManager.unregisterNetworkCallback(callback) }  // ③ thôi nghe
    }.distinctUntilChanged() // ④ bỏ giá trị lặp
        .conflate()
}