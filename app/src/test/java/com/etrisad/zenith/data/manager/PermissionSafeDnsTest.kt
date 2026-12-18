package com.etrisad.zenith.data.manager

import okhttp3.Dns
import org.junit.Test
import java.net.UnknownHostException

class PermissionSafeDnsTest {

    @Test(expected = UnknownHostException::class)
    fun missingNetworkPermissionBecomesAnIoError() {
        // An IOException is what OkHttp hands to the caller; a SecurityException would crash the app.
        val noPermission = object : Dns {
            override fun lookup(hostname: String) = throw SecurityException("Permission denied (missing INTERNET permission?)")
        }
        PermissionSafeDns(noPermission).lookup("api.github.com")
    }
}
