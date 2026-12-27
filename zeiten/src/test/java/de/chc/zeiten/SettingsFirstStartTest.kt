package de.chc.zeiten

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Source
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.FileNotFoundException
import java.nio.file.Files

/** The settings file is written for the first time in the moment in which it is read: the page must get the settings, not an error. */
class SettingsFirstStartTest {
    private object Text : OkioSerializer<String> {
        override val defaultValue = "nothing"
        override suspend fun readFrom(source: BufferedSource) = source.readUtf8()
        override suspend fun writeTo(t: String, sink: BufferedSink) { sink.writeUtf8(t) }
    }
    @Test fun writtenWhileItIsRead() = runBlocking {
        val file = Files.createTempDirectory("exm").resolve("settings.pb").toOkioPath()
        var opened = 0
        val disk = object : ForwardingFileSystem(FileSystem.SYSTEM) {
            override fun source(file: Path): Source {
                if (opened++ == 0) { FileSystem.SYSTEM.write(file) { writeUtf8("stored") }; throw FileNotFoundException("$file (No such file or directory)") }
                return super.source(file)
            }
        }
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try { assertEquals("stored", DataStoreFactory.create(OkioStorage(disk, Text, producePath = { file }), scope = scope).data.first()) } finally { scope.cancel() }
    }
}
