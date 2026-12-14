package com.example.worklink.ui.admin

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import com.example.worklink.data.model.AdminJob
import com.example.worklink.data.model.JobStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.worklink.databinding.ItemAdminJobBinding

/** Danh sách tin chờ duyệt. Một adapter duy nhất cho cả vòng đời màn hình; lọc xong chỉ cần submitList. */
class AdminJobAdapter(
    private val onDetail: (AdminJob) -> Unit,
    private val onApprove: (AdminJob) -> Unit,
    private val onReject: (AdminJob) -> Unit
) : ListAdapter<AdminJob, AdminJobAdapter.JobViewHolder>(DIFF) {

    /** ViewHolder giữ ViewBinding của dòng (Lecture 8). */
    class JobViewHolder(val binding: ItemAdminJobBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JobViewHolder =
        JobViewHolder(ItemAdminJobBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: JobViewHolder, position: Int) {
        val job = getItem(position)
        val context = holder.binding.root.context

        holder.binding.tvAdminJobTitle.text = job.title
        holder.binding.tvAdminJobCompany.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_company), job.company
        )
        holder.binding.tvAdminJobDate.text = context.getString(R.string.admin_job_posted_date, DATE_FORMAT.format(Date(job.postedAt)))
        holder.binding.tvAdminJobLocation.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_location), job.location
        )
        holder.binding.tvAdminJobSalary.text = context.getString(
            R.string.admin_labeled_value, context.getString(R.string.admin_job_salary), salaryText(context, job)
        )
        holder.binding.tvAdminJobType.text = context.getString(R.string.admin_job_type_value, job.jobType)

        holder.binding.tvAdminJobStatus.setText(job.status.labelRes())
        holder.binding.tvAdminJobStatus.setBackgroundResource(job.status.badgeBackground())
        holder.binding.tvAdminJobStatus.setTextColor(ContextCompat.getColor(context, job.status.badgeTextColor()))

        // Chỉ tin đang chờ duyệt mới có nút Duyệt / Từ chối.
        val isPending = job.status == JobStatus.PENDING
        holder.binding.btnAdminJobApprove.visibility = if (isPending) View.VISIBLE else View.GONE
        holder.binding.btnAdminJobReject.visibility = if (isPending) View.VISIBLE else View.GONE

        holder.binding.btnAdminJobDetail.setOnClickListener { onDetail(job) }
        holder.binding.btnAdminJobApprove.setOnClickListener { onApprove(job) }
        holder.binding.btnAdminJobReject.setOnClickListener { onReject(job) }
    }

    private fun salaryText(context: Context, job: AdminJob): String {
        if (job.salaryMin <= 0 && job.salaryMax <= 0) return context.getString(R.string.admin_job_salary_negotiable)
        return context.getString(
            R.string.admin_job_salary_range, job.salaryMin / MILLION, job.salaryMax / MILLION
        )
    }

    private companion object {
        const val MILLION = 1_000_000L
        val DATE_FORMAT = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val DIFF = object : DiffUtil.ItemCallback<AdminJob>() {
            override fun areItemsTheSame(oldItem: AdminJob, newItem: AdminJob) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AdminJob, newItem: AdminJob) = oldItem == newItem
        }
    }
}
