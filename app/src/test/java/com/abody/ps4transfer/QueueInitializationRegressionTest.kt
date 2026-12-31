package com.abody.ps4transfer

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueInitializationRegressionTest {
    @Test
    fun queueViewsExistBeforeInitialRenderAndUploadCallbackAccess() {
        val sourceFile = File("src/main/java/com/abody/ps4transfer/MainActivity.kt")
        assertTrue("MainActivity source must be available to this regression test", sourceFile.isFile)
        val source = sourceFile.readText(Charsets.UTF_8)
        val createActivity = source.indexOf("override fun onCreate")
        val queueSummaryInit = source.indexOf("queueSummary = text(", createActivity)
        val queueBoxInit = source.indexOf("queueBox = LinearLayout(this)", createActivity)
        val firstQueueRender = source.indexOf("renderQueue()", createActivity)
        val uploadCallbackAccess = source.indexOf("for (i in 0 until queueBox.childCount)")
        assertTrue("queueSummary must be initialized in onCreate", queueSummaryInit > createActivity)
        assertTrue("queueBox must be initialized in onCreate", queueBoxInit > createActivity)
        assertTrue("queue views must be initialized before the first render", queueSummaryInit < firstQueueRender && queueBoxInit < firstQueueRender)
        assertTrue("upload callback must only access queueBox after its initialization", uploadCallbackAccess > queueBoxInit)
    }
}
