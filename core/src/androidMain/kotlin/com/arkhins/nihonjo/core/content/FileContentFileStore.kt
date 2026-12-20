package com.arkhins.nihonjo.core.content

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Downloaded course files in [directory], each written whole before it replaces the old one. */
class FileContentFileStore(private val directory: File) : ContentFileStore {

    override suspend fun read(name: String): String? = withContext(Dispatchers.IO) {
        File(directory, name).takeIf { it.isFile }?.readText()
    }

    override suspend fun write(name: String, text: String) = withContext(Dispatchers.IO) {
        val target = File(directory, name)
        target.parentFile?.mkdirs()
        val temporary = File(directory, "$name.part")
        temporary.writeText(text)
        if (!temporary.renameTo(target)) {
            target.delete()
            temporary.renameTo(target)
        }
        Unit
    }

}
