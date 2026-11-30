package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class FastingPlan(
    val code: String,
    val fastingHours: Int,
    val eatingHours: Int,
    val description: String
) {
    P12_12("12-12", 12, 12, "新手入门，温和适应昼夜节律"),
    P14_10("14-10", 14, 10, "日常轻松控卡，降低晚间加餐"),
    P16_8("16-8", 16, 8, "经典推荐，兼顾饱腹感与高效燃脂"),
    P18_6("18-6", 18, 6, "进阶燃脂方案，更长脂肪氧化窗口"),
    P20_4("20-4", 20, 4, "高阶勇士方案，请留意蛋白质摄入"),
    CUSTOM("自定义", 16, 8, "按个人作息自由设定禁食小时数");

    companion object {
        fun fromCode(code: String): FastingPlan =
            entries.firstOrNull { it.name == code || it.code == code } ?: P16_8
    }
}

enum class FastingStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED
}

@Serializable
@Entity(
    tableName = "fasting_sessions",
    indices = [Index("status"), Index("startTimeMillis")]
)
data class FastingSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val planType: String,
    val targetFastingHours: Int,
    val startTimeMillis: Long,
    val plannedEndTimeMillis: Long,
    val endTimeMillis: Long? = null,
    val status: String = FastingStatus.ACTIVE.name,
    val note: String = ""
)
