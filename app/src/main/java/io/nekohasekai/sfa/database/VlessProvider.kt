package io.nekohasekai.sfa.database

import android.os.Parcelable
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import androidx.room.Delete
import kotlinx.parcelize.Parcelize

@Entity(tableName = "vless_providers")
@Parcelize
class VlessProvider(
    @PrimaryKey(autoGenerate = true) var id: Long = 0L,
    var userOrder: Long = 0L,
    var name: String = "",
    var tag: String = "",
    var server: String = "",
    var serverPort: Int = 443,
    var uuid: String = "",
    var sni: String = "",
    var insecure: Boolean = true,
    var fingerprint: String = "chrome",
    var transportType: String = "ws",
    var transportPath: String = "/",
    var transportHost: String = "",
    var flow: String = "",
    var security: String = "reality",
    var isActive: Boolean = true,
) : Parcelable {

    @androidx.room.Dao
    interface Dao {
        @Insert
        fun insert(provider: VlessProvider): Long

        @Update
        fun update(provider: VlessProvider): Int

        @Delete
        fun delete(provider: VlessProvider): Int

        @Query("SELECT * FROM vless_providers ORDER BY userOrder ASC")
        fun list(): List<VlessProvider>

        @Query("SELECT * FROM vless_providers WHERE id = :id")
        fun get(id: Long): VlessProvider?

        @Query("SELECT * FROM vless_providers WHERE isActive = 1 ORDER BY userOrder ASC")
        fun listActive(): List<VlessProvider>

        @Query("SELECT MAX(userOrder) + 1 FROM vless_providers")
        fun nextOrder(): Long?
    }
}
