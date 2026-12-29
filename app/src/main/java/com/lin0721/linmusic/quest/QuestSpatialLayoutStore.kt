package com.lin0721.linmusic.quest

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 两个空间胶囊的布局状态：可在「设置 → 外观 → 空间胶囊位置」里用上下左右前后按钮微调。
 *
 *  - x / y：dp，对应 WindowModifier.offset(x=…, y=…)（已含 anchor 语义，和 3D 编辑器的 appAnchorOffset 一致）
 *  - z：OffsetStep 整数档位 -5..5（正 = 靠近用户一侧）
 */
object QuestSpatialLayoutStore {
    private const val PREFS = "quest_spatial_layout"
    private const val K_NAV_X = "nav_x"
    private const val K_NAV_Y = "nav_y"
    private const val K_NAV_Z = "nav_z"
    private const val K_DOCK_X = "dock_x"
    private const val K_DOCK_Y = "dock_y"
    private const val K_DOCK_Z = "dock_z"

    // 2026-12-29 用户当前保存的胶囊位置（再次固化为默认值）
    const val DEFAULT_NAV_X = 102f
    const val DEFAULT_NAV_Y = -12f
    const val DEFAULT_NAV_Z = 0
    const val DEFAULT_DOCK_X = 8f
    const val DEFAULT_DOCK_Y = -30f
    const val DEFAULT_DOCK_Z = 5

    /** 每次点按 XY 调整的步长（dp）与 Z 档位步长 */
    const val XY_STEP = 4f
    const val Z_STEP = 1
    const val MIN_Z = -5
    const val MAX_Z = 5

    private var prefs: SharedPreferences? = null

    var navX by mutableFloatStateOf(DEFAULT_NAV_X); private set
    var navY by mutableFloatStateOf(DEFAULT_NAV_Y); private set
    var navZ by mutableIntStateOf(DEFAULT_NAV_Z); private set
    var dockX by mutableFloatStateOf(DEFAULT_DOCK_X); private set
    var dockY by mutableFloatStateOf(DEFAULT_DOCK_Y); private set
    var dockZ by mutableIntStateOf(DEFAULT_DOCK_Z); private set

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        navX = sp.getFloat(K_NAV_X, DEFAULT_NAV_X)
        navY = sp.getFloat(K_NAV_Y, DEFAULT_NAV_Y)
        navZ = sp.getInt(K_NAV_Z, DEFAULT_NAV_Z).coerceIn(MIN_Z, MAX_Z)
        dockX = sp.getFloat(K_DOCK_X, DEFAULT_DOCK_X)
        dockY = sp.getFloat(K_DOCK_Y, DEFAULT_DOCK_Y)
        dockZ = sp.getInt(K_DOCK_Z, DEFAULT_DOCK_Z).coerceIn(MIN_Z, MAX_Z)
        prefs = sp
    }

    fun adjustNav(dx: Float = 0f, dy: Float = 0f, dz: Int = 0) {
        navX += dx
        navY += dy
        navZ = (navZ + dz).coerceIn(MIN_Z, MAX_Z)
        persist()
    }

    fun adjustDock(dx: Float = 0f, dy: Float = 0f, dz: Int = 0) {
        dockX += dx
        dockY += dy
        dockZ = (dockZ + dz).coerceIn(MIN_Z, MAX_Z)
        persist()
    }

    fun resetNav() {
        navX = DEFAULT_NAV_X; navY = DEFAULT_NAV_Y; navZ = DEFAULT_NAV_Z
        persist()
    }

    fun resetDock() {
        dockX = DEFAULT_DOCK_X; dockY = DEFAULT_DOCK_Y; dockZ = DEFAULT_DOCK_Z
        persist()
    }

    fun resetAll() {
        navX = DEFAULT_NAV_X; navY = DEFAULT_NAV_Y; navZ = DEFAULT_NAV_Z
        dockX = DEFAULT_DOCK_X; dockY = DEFAULT_DOCK_Y; dockZ = DEFAULT_DOCK_Z
        persist()
    }

    private fun persist() {
        prefs?.edit()
            ?.putFloat(K_NAV_X, navX)
            ?.putFloat(K_NAV_Y, navY)
            ?.putInt(K_NAV_Z, navZ)
            ?.putFloat(K_DOCK_X, dockX)
            ?.putFloat(K_DOCK_Y, dockY)
            ?.putInt(K_DOCK_Z, dockZ)
            ?.apply()
    }
}
