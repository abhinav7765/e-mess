package com.abhinav.shivshakti

import com.abhinav.shivshakti.adapter.ImageAdapter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.abhinav.shivshakti.databinding.ItemDateHeaderBinding
import com.abhinav.shivshakti.databinding.ItemFoodMenuBinding

// Sealed class to represent different items in the RecyclerView
sealed class DisplayableItem {
    data class Meal(val foodItem: FoodItem) : DisplayableItem()
    data class Header(val date: String) : DisplayableItem()
}

// Updated data class to support multiple image URLs
data class FoodItem(
    val name: String = "",
    val imageUrls: List<String> = emptyList(),
    val mealTime: String = "",
    val date: String = ""
)

class FoodMenuAdapter :
    ListAdapter<DisplayableItem, FoodMenuAdapter.BaseViewHolder<*>>(DiffCallback()) {

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_MEAL = 1
    }

    abstract class BaseViewHolder<T>(binding: ViewBinding) : RecyclerView.ViewHolder(binding.root) {
        abstract fun bind(item: T)
    }

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is DisplayableItem.Header -> TYPE_HEADER
            is DisplayableItem.Meal -> TYPE_MEAL
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BaseViewHolder<*> {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> {
                val binding = ItemDateHeaderBinding.inflate(inflater, parent, false)
                HeaderViewHolder(binding)
            }

            TYPE_MEAL -> {
                val binding = ItemFoodMenuBinding.inflate(inflater, parent, false)
                MealViewHolder(binding)
            }

            else -> throw IllegalArgumentException("Invalid view type")
        }
    }

    override fun onBindViewHolder(holder: BaseViewHolder<*>, position: Int) {
        when (val item = getItem(position)) {
            is DisplayableItem.Header -> (holder as HeaderViewHolder).bind(item)
            is DisplayableItem.Meal -> (holder as MealViewHolder).bind(item)
        }
    }

    class MealViewHolder(private val binding: ItemFoodMenuBinding) :
        BaseViewHolder<DisplayableItem.Meal>(binding) {

        override fun bind(item: DisplayableItem.Meal) {
            binding.tvFoodName.text = item.foodItem.name
            binding.tvLabel.text = item.foodItem.mealTime

            // Setup the nested RecyclerView for images
            val imageAdapter = ImageAdapter(item.foodItem.imageUrls)

            binding.rvImages.apply {
                adapter = imageAdapter
                layoutManager =
                    LinearLayoutManager(itemView.context, LinearLayoutManager.HORIZONTAL, false)
            }
        }
    }


    class HeaderViewHolder(private val binding: ItemDateHeaderBinding) :
        BaseViewHolder<DisplayableItem.Header>(binding) {
        override fun bind(item: DisplayableItem.Header) {
            binding.tvDateHeader.text = item.date
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<DisplayableItem>() {
        override fun areItemsTheSame(oldItem: DisplayableItem, newItem: DisplayableItem): Boolean {
            return if (oldItem is DisplayableItem.Meal && newItem is DisplayableItem.Meal) {
                oldItem.foodItem.date == newItem.foodItem.date && oldItem.foodItem.mealTime == newItem.foodItem.mealTime
            } else if (oldItem is DisplayableItem.Header && newItem is DisplayableItem.Header) {
                oldItem.date == newItem.date
            } else {
                false
            }
        }

        override fun areContentsTheSame(
            oldItem: DisplayableItem,
            newItem: DisplayableItem
        ): Boolean {
            return oldItem == newItem
        }
    }
}
