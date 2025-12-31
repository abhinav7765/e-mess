package com.abhinav.shivshakti.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.abhinav.shivshakti.databinding.ItemImageBinding

class ImageAdapter(private val images: List<String>) :
    RecyclerView.Adapter<ImageAdapter.ImageViewHolder>() {

    var onImageClick: ((String) -> Unit)? = null

    class ImageViewHolder(val binding: ItemImageBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val binding = ItemImageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ImageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        val imageUrl = images[position]

        Glide.with(holder.binding.root)
            .load(imageUrl)
            .centerCrop()
            .into(holder.binding.ivFood)

        holder.binding.ivFood.setOnClickListener {
            onImageClick?.invoke(imageUrl)
        }
    }

    override fun getItemCount(): Int = images.size
}
