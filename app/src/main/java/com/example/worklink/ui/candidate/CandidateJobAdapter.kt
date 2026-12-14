package com.example.worklink.ui.candidate

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.example.worklink.R
import com.example.worklink.databinding.ItemCandidateLatestJobBinding
import com.example.worklink.databinding.ItemCandidateRecommendedJobBinding

/**
 * Danh sách việc làm (Khám phá, Đã lưu). Hai kiểu thẻ: ngang (Đề xuất) và dọc (Cập nhật mới / Đã lưu).
 * Dữ liệu là bất biến: đổi trạng thái lưu thì gửi danh sách mới qua submitList, DiffUtil tự cập nhật đúng dòng.
 * ViewHolder giữ ViewBinding của dòng (Lecture 8), không dùng findViewById.
 */
class CandidateJobAdapter(
    private val isHorizontalCard: Boolean,
    private val onJobClick: (CandidateJobItem) -> Unit,
    private val onBookmarkClick: (CandidateJobItem) -> Unit
) : ListAdapter<CandidateJobItem, CandidateJobAdapter.CandidateJobViewHolder>(DIFF) {

    /** binding là ItemCandidateRecommendedJobBinding (thẻ ngang) hoặc ItemCandidateLatestJobBinding (thẻ dọc). */
    inner class CandidateJobViewHolder(
        private val binding: ViewBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(job: CandidateJobItem) {
            when (binding) {
                is ItemCandidateRecommendedJobBinding -> bindRecommendedCard(binding, job)
                is ItemCandidateLatestJobBinding -> bindLatestCard(binding, job)
            }
            binding.root.setOnClickListener { onJobClick(job) }
        }

        private fun bindRecommendedCard(b: ItemCandidateRecommendedJobBinding, job: CandidateJobItem) {
            b.tvCandidateRecJobTitle.text = job.title
            b.tvCandidateRecCompanyName.text = job.company
            b.tvCandidateRecLocation.text = job.location
            b.tvCandidateRecPostedTime.text = job.postedTime
            b.tvCandidateRecSource.text = job.badge
            b.ivCandidateRecCompanyLogo.setImageResource(R.drawable.ic_briefcase)

            b.btnCandidateRecBookmark.apply {
                renderBookmark(job.isSaved)
                setOnClickListener { onBookmarkClick(job) }
            }
        }

        private fun bindLatestCard(b: ItemCandidateLatestJobBinding, job: CandidateJobItem) {
            b.tvCandidateLatestJobTitle.text = job.title
            b.tvCandidateLatestCompanyName.text = job.company
            b.tvCandidateLatestMeta.text =
                b.root.context.getString(R.string.candidate_job_meta, job.location, job.postedTime)
            b.ivCandidateLatestCompanyLogo.setImageResource(R.drawable.ic_briefcase)

            b.btnCandidateLatestBookmark.apply {
                renderBookmark(job.isSaved)
                setOnClickListener { onBookmarkClick(job) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CandidateJobViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = if (isHorizontalCard) {
            ItemCandidateRecommendedJobBinding.inflate(inflater, parent, false)
        } else {
            ItemCandidateLatestJobBinding.inflate(inflater, parent, false)
        }
        return CandidateJobViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CandidateJobViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<CandidateJobItem>() {
            override fun areItemsTheSame(oldItem: CandidateJobItem, newItem: CandidateJobItem) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CandidateJobItem, newItem: CandidateJobItem) =
                oldItem == newItem
        }
    }
}
