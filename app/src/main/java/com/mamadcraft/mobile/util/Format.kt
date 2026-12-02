package com.mamadcraft.mobile.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import java.util.Locale

/** Lightweight factory for ViewModels with manual constructor arguments. */
class VmFactory<T : ViewModel>(private val creator: () -> T) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
}

object Format {

    fun bytes(value: Long): String = when {
        value >= 1_000_000 -> String.format(Locale.US, "%.1f MB", value / 1_000_000.0)
        value >= 1_000 -> String.format(Locale.US, "%.1f KB", value / 1_000.0)
        else -> "$value B"
    }

    fun date(timestampMs: Long): String {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return formatter.format(java.util.Date(timestampMs))
    }
}
