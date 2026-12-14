package com.example.worklink.ui.candidate

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.worklink.R
import android.widget.ImageView

/**
 * Danh sách việc làm (Khám phá, Đã lưu). Hai kiểu thẻ: ngang (Đề xuất) và dọc (Cập nhật mới / Đã lưu).
 * Dữ liệu là bất biến: đổi trạng thái lưu thì gửi danh sách mới qua submitList, DiffUtil tự cập nhật đúng dòng.
 */
class CandidateJobAdapter(
    private val isHorizontalCard: Boolean,
    private val onJobClick: (CandidateJobItem) -> Unit,
    private val onBookmarkClick: (CandidateJobItem) -> Unit
) : ListAdapter<CandidateJobItem, CandidateJobAdapter.CandidateJobViewHolder>(DIFF) {

    inner class CandidateJobViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(job: CandidateJobItem) {
            if (isHorizontalCard) bindRecommendedCard(job) else bindLatestCard(job)
            itemView.setOnClickListener { onJobClick(job) }
        }

        private fun bindRecommendedCard(job: CandidateJobItem) {
            itemView.findViewById<TextView>(R.id.tv_candidate_rec_job_title).text = job.title
            itemView.findViewById<TextView>(R.id.tv_candidate_rec_company_name).text = job.company
            itemView.findViewById<TextView>(R.id.tv_candidate_rec_location).text = job.location
            itemView.findViewById<TextView>(R.id.tv_candidate_rec_posted_time).text = job.postedTime
            itemView.findViewById<TextView>(R.id.tv_candidate_rec_source).text = job.badge
            itemView.findViewById<ImageView>(R.id.iv_candidate_rec_company_logo).setImageResource(R.drawable.ic_briefcase)

            itemView.findViewById<ImageButton>(R.id.btn_candidate_rec_bookmark).apply {
                renderBookmark(job.isSaved)
                setOnClickListener { onBookmarkClick(job) }
            }
        }

        private fun bindLatestCard(job: CandidateJobItem) {
            itemView.findViewById<TextView>(R.id.tv_candidate_latest_job_title).text = job.title
            itemView.findViewById<TextView>(R.id.tv_candidate_latest_company_name).text = job.company
            itemView.findViewById<TextView>(R.id.tv_candidate_latest_meta).text =
                itemView.context.getString(R.string.candidate_job_meta, job.location, job.postedTime)
            itemView.findViewById<ImageView>(R.id.iv_candidate_latest_company_logo).setImageResource(R.drawable.ic_briefcase)

            itemView.findViewById<ImageButton>(R.id.btn_candidate_latest_bookmark).apply {
                renderBookmark(job.isSaved)
                setOnClickListener { onBookmarkClick(job) }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CandidateJobViewHolder {
        val layoutRes = if (isHorizontalCard) {
            R.layout.item_candidate_recommended_job
        } else {
            R.layout.item_candidate_latest_job
        }
        val view = LayoutInflater.from(parent.context).inflate(layoutRes, parent, false)
        return CandidateJobViewHolder(view)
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
