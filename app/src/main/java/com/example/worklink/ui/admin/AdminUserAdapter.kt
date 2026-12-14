package com.example.worklink.ui.admin

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.data.model.AdminUser
import com.example.worklink.databinding.ItemAdminUserBinding

/** Danh sách người dùng. Một adapter duy nhất; lọc xong chỉ cần submitList. */
class AdminUserAdapter(
    private val onClick: (AdminUser) -> Unit
) : ListAdapter<AdminUser, AdminUserAdapter.UserViewHolder>(DIFF) {

    /** ViewHolder giữ ViewBinding của dòng (Lecture 8). */
    class UserViewHolder(val binding: ItemAdminUserBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder =
        UserViewHolder(ItemAdminUserBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = getItem(position)
        val context = holder.binding.root.context

        holder.binding.tvAdminUserAvatar.text = user.name.firstOrNull()?.uppercase() ?: "?"
        holder.binding.tvAdminUserName.text = user.name
        holder.binding.tvAdminUserEmail.text = user.email
        holder.binding.tvAdminUserRole.setText(user.role.labelRes())

        holder.binding.tvAdminUserStatus.setText(user.status.labelRes())
        holder.binding.tvAdminUserStatus.setBackgroundResource(user.status.badgeBackground())
        holder.binding.tvAdminUserStatus.setTextColor(ContextCompat.getColor(context, user.status.badgeTextColor()))
        holder.binding.root.setOnClickListener { onClick(user) }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<AdminUser>() {
            override fun areItemsTheSame(oldItem: AdminUser, newItem: AdminUser) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AdminUser, newItem: AdminUser) = oldItem == newItem
        }
    }
}
