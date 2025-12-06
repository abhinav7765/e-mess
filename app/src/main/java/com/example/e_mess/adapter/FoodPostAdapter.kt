import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.e_mess.data.Post
import com.example.e_mess.databinding.ItemFoodPostBinding

class FoodPostAdapter(
    private val posts: List<Post>,
    private val imageClickListener: ((String) -> Unit)? = null
) : RecyclerView.Adapter<FoodPostAdapter.FoodPostViewHolder>() {

    inner class FoodPostViewHolder(val binding: ItemFoodPostBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodPostViewHolder {
        val binding = ItemFoodPostBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return FoodPostViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FoodPostViewHolder, position: Int) {
        val post = posts[position]
        holder.binding.tvLabel.text = post.label

        val imageAdapter = ImageAdapter(post.images)
        imageAdapter.onImageClick = { imageUrl ->
            // Forward click to fragment
            imageClickListener?.invoke(imageUrl)
        }

        holder.binding.rvImages.apply {
            layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
            adapter = imageAdapter
        }
    }

    override fun getItemCount(): Int = posts.size
}
