package com.etrisad.zenith.admin

import com.etrisad.zenith.i18n.StringKey
import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.i18n.AppStringsHolder
class ZenithDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        AppStringsHolder.current.t(StringKey.Text.zenithTamperProtectionIsActiveRemoving) +
            AppStringsHolder.current.t(StringKey.Text.andItsShieldsChangedWithoutYour)

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, ZenithDeviceAdminReceiver::class.java)
    }
}
