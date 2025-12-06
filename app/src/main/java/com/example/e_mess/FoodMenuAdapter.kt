package com.example.e_mess

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.e_mess.databinding.ItemFoodMenuBinding

class FoodMenuAdapter(private var menuItems: List<FoodItem>) : RecyclerView.Adapter<FoodMenuAdapter.ViewHolder>() {

    fun updateData(newMenuItems: List<FoodItem>) {
        menuItems = newMenuItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemFoodMenuBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(menuItems[position])
    }

    override fun getItemCount() = menuItems.size

    inner class ViewHolder(private val binding: ItemFoodMenuBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: FoodItem) {
            binding.tvFoodName.text = item.name
            Glide.with(binding.ivFoodImage.context)
                .load(item.imageUrl)
                .placeholder(R.mipmap.ic_launcher) // Optional placeholder
                .into(binding.ivFoodImage)
        }
    }
}

data class FoodItem(
    val name: String = "",
    val imageUrl: String = "",
    val mealTime: String = "",
    val date: String = ""
)
