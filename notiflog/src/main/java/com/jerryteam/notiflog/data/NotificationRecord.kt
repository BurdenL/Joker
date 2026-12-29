package com.jerryteam.notiflog.data

data class NotificationRecord(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val subText: String,
    val channelId: String,
    val postTime: Long,
    val isOngoing: Boolean,
    val category: String
)

data class PackageFilterOption(
    val packageName: String,
    val appName: String,
    val count: Int
)

data class ExportLabels(
    val app: String,
    val packageName: String,
    val time: String,
    val channel: String,
    val category: String,
    val ongoing: String,
    val title: String,
    val text: String,
    val subText: String,
    val yes: String,
    val no: String,
    val none: String
)
