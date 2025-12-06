import androidx.room.Entity
import androidx.room.PrimaryKey

// Purchase.kt
@Entity
data class Purchase(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val username: String,
    val planName: String,
    val price: Int,
    val date: Long
)
