import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

// PurchaseDao.kt
@Dao
interface PurchaseDao {
    @Insert
    suspend fun insertPurchase(purchase: Purchase)

    @Query("SELECT * FROM Purchase WHERE username = :username")
    suspend fun getPurchasesByUser(username: String): List<Purchase>
}
