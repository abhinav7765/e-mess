package com.abhinav.shivshakti

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abhinav.shivshakti.databinding.ItemFeedbackBinding
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Locale

class FeedbackAdapter :
    ListAdapter<DocumentSnapshot, FeedbackAdapter.ViewHolder>(FeedbackDiffCallback()) {

    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding =
            ItemFeedbackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), dateFormat)
    }

    class ViewHolder(private val binding: ItemFeedbackBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(snapshot: DocumentSnapshot, dateFormat: SimpleDateFormat) {
            binding.tvFeedbackText.text = snapshot.getString("feedback")
            binding.tvUserName.text = snapshot.getString("user_name") ?: "Unknown User"
            val timestamp = snapshot.getTimestamp("timestamp")
            binding.tvFeedbackDate.text = timestamp?.toDate()?.let { dateFormat.format(it) } ?: ""
        }
    }
}

class FeedbackDiffCallback : DiffUtil.ItemCallback<DocumentSnapshot>() {
    override fun areItemsTheSame(oldItem: DocumentSnapshot, newItem: DocumentSnapshot): Boolean {
        return oldItem.id == newItem.id
    }

    override fun areContentsTheSame(oldItem: DocumentSnapshot, newItem: DocumentSnapshot): Boolean {
        return oldItem.getString("feedback") == newItem.getString("feedback") &&
                oldItem.getString("user_name") == newItem.getString("user_name") &&
                oldItem.getTimestamp("timestamp") == newItem.getTimestamp("timestamp")
    }
}
