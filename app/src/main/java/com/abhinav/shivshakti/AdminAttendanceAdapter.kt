package com.abhinav.shivshakti

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.navigation.findNavController
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.abhinav.shivshakti.databinding.ItemAdminAttendanceBinding

data class UserAttendance(
    val userId: String,
    val name: String,
    val batch: String,
    var status: String
)

class AdminAttendanceAdapter(private val locationId: String) :
    ListAdapter<UserAttendance, AdminAttendanceAdapter.ViewHolder>(UserAttendanceDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding =
            ItemAdminAttendanceBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val user = getItem(position)
        holder.bind(user)
        holder.itemView.setOnClickListener {
            val action =
                AdminAttendanceFragmentDirections.actionAdminAttendanceFragmentToAdminUserAttendanceFragment(
                    user.userId,
                    locationId
                )
            it.findNavController().navigate(action)
        }
    }

    class ViewHolder(private val binding: ItemAdminAttendanceBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(user: UserAttendance) {
            binding.tvUserName.text = user.name
            binding.tvUserBatch.text =
                binding.root.context.getString(R.string.batch_format, user.batch)
            binding.tvAttendanceStatus.text = user.status

            val context = binding.root.context
            val statusColor = when (user.status.lowercase()) {
                "present" -> R.color.status_present
                "leave" -> R.color.status_on_leave
                "pending" -> R.color.status_pending
                "absent" -> R.color.status_absent
                "holiday" -> R.color.status_holiday
                else -> R.color.status_unmarked
            }
            val drawable = binding.tvAttendanceStatus.background.mutate()
            drawable.setTint(ContextCompat.getColor(context, statusColor))
            binding.tvAttendanceStatus.background = drawable
        }
    }
}

class UserAttendanceDiffCallback : DiffUtil.ItemCallback<UserAttendance>() {
    override fun areItemsTheSame(oldItem: UserAttendance, newItem: UserAttendance): Boolean {
        return oldItem.userId == newItem.userId
    }

    override fun areContentsTheSame(oldItem: UserAttendance, newItem: UserAttendance): Boolean {
        return oldItem == newItem
    }
}
