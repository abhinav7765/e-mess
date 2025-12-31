package com.abhinav.shivshakti.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abhinav.shivshakti.User
import com.abhinav.shivshakti.databinding.ItemSubscriptionUserBinding

class SubscriptionUserAdapter(
    private val onSubscriptionChanged: (User, Boolean) -> Unit
) : ListAdapter<User, SubscriptionUserAdapter.UserViewHolder>(UserDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val binding = ItemSubscriptionUserBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return UserViewHolder(binding)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = getItem(position)
        holder.bind(user)
    }

    inner class UserViewHolder(private val binding: ItemSubscriptionUserBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(user: User) {
            binding.userNameTextView.text = user.name
            binding.userBatchTextView.text = user.batch
            binding.userEmailTextView.text = user.email
            binding.subscriptionSwitch.isChecked = user.subscribed

            binding.subscriptionSwitch.setOnCheckedChangeListener { _, isChecked ->
                onSubscriptionChanged(user, isChecked)
            }
        }
    }

    class UserDiffCallback : DiffUtil.ItemCallback<User>() {
        override fun areItemsTheSame(oldItem: User, newItem: User): Boolean {
            return oldItem.uid == newItem.uid
        }

        override fun areContentsTheSame(oldItem: User, newItem: User): Boolean {
            return oldItem == newItem
        }
    }
}
