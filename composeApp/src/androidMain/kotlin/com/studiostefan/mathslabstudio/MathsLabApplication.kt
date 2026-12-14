package com.studiostefan.mathslabstudio

import android.app.ActivityManager
import android.app.Application
import com.studiostefan.mathslabstudio.langton.AndroidLangtonStore
import com.studiostefan.mathslabstudio.langton.LangtonController

class MathsLabApplication : Application() {
    val langton: LangtonController by lazy {
        val manager = getSystemService(ActivityManager::class.java)
        val memory = ActivityManager.MemoryInfo()
        val runtime = Runtime.getRuntime()
        val heap = runtime.maxMemory()
        LangtonController(AndroidLangtonStore(this), memoryBudget = heap / 3, memoryPressure = {
            manager.getMemoryInfo(memory)
            memory.lowMemory || runtime.totalMemory() - runtime.freeMemory() > heap * 4 / 5
        })
    }
}
