package com.abhinav.shivshakti

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import java.text.SimpleDateFormat
import java.util.Locale

class PaymentHistoryAdapter(private val paymentList: List<Payment>) :
    RecyclerView.Adapter<PaymentHistoryAdapter.PaymentViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PaymentViewHolder {
        val itemView = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_payment_history, parent, false)
        return PaymentViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: PaymentViewHolder, position: Int) {
        val currentItem = paymentList[position]
        holder.bind(currentItem)
    }

    override fun getItemCount() = paymentList.size

    class PaymentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val amountTextView: TextView = itemView.findViewById(R.id.tvPaymentAmount)
        private val dateTextView: TextView = itemView.findViewById(R.id.tvPaymentDate)
        private val methodChip: Chip = itemView.findViewById(R.id.tvPaymentMethod)
        private val adminTextView: TextView = itemView.findViewById(R.id.tvAdminName)

        fun bind(payment: Payment) {
            amountTextView.text = String.format(Locale.getDefault(), "₹%.2f", payment.amount)
            payment.timestamp?.toDate()?.let {
                val sdf = SimpleDateFormat("dd/MM/yyyy 'at' hh:mm a", Locale.getDefault())
                dateTextView.text = sdf.format(it)
            }
            methodChip.text = payment.paymentMethod
            adminTextView.text = "Added by: ${payment.adminName}"
        }
    }
}
