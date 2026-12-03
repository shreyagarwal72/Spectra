// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import java.io.File

/** Stores the caller photo as a small square JPEG in app-private storage so it survives restarts. */
object FakeCallAvatarStore {
    private const val SIZE = 512

    fun importUri(ctx: Context, uri: Uri): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SIZE && bounds.outHeight / (sample * 2) >= SIZE) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        bmp?.let { save(ctx, it) }
    }.getOrNull()

    fun importContactPhoto(ctx: Context, contactId: Long): String? = runCatching {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        val bmp = ContactsContract.Contacts.openContactPhotoInputStream(ctx.contentResolver, uri, true)
            ?.use { BitmapFactory.decodeStream(it) }
        bmp?.let { save(ctx, it) }
    }.getOrNull()

    fun clear(ctx: Context) {
        ctx.filesDir.listFiles { f -> f.name.startsWith("fake_call_avatar_") }?.forEach { it.delete() }
    }

    private fun save(ctx: Context, src: Bitmap): String {
        val side = minOf(src.width, src.height)
        val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = if (side > SIZE) Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true) else cropped
        clear(ctx)
        val file = File(ctx.filesDir, "fake_call_avatar_${System.currentTimeMillis()}.jpg")
        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.absolutePath
    }
}
