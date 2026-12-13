package com.example.worklink.ui.employer.post

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.CheckBox
import android.widget.RadioGroup
import android.widget.ScrollView
import androidx.lifecycle.lifecycleScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.dp
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.toast
import com.example.worklink.data.db.entity.JobEntity
import com.example.worklink.data.model.JobStatus
import com.example.worklink.ui.candidate.cv.CvDates
import com.example.worklink.ui.candidate.cv.CvField
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Đăng tin tuyển dụng (Figma "Nhà tuyển dụng - Đăng tin tuyển dụng").
 * "Đăng tin" tạo bản ghi jobs trạng thái PENDING (chờ Admin duyệt) và báo cho Admin.
 * "Lưu nháp" lưu các ô vào AppPreferences (theo tài khoản), mở lại form thì điền lại.
 */
class PostJobActivity : BaseActivity() {

    private lateinit var scroll: ScrollView
    private lateinit var title: CvField
    private lateinit var company: CvField
    private lateinit var category: CvField
    private lateinit var province: CvField
    private lateinit var address: CvField
    private lateinit var jobType: CvField
    private lateinit var workMode: RadioGroup
    private lateinit var negotiable: CheckBox
    private lateinit var salaryFrom: CvField
    private lateinit var salaryTo: CvField
    private lateinit var quantity: CvField
    private lateinit var deadline: CvField
    private lateinit var experience: CvField
    private lateinit var education: CvField
    private lateinit var skills: CvField
    private lateinit var description: CvField
    private lateinit var requirements: CvField
    private lateinit var benefits: CvField
    private lateinit var contactName: CvField
    private lateinit var contactEmail: CvField
    private lateinit var contactPhone: CvField

    /** Tên ô -> CvField: dùng cho lưu / nạp nháp. */
    private val draftFields by lazy {
        mapOf(
            "title" to title, "company" to company, "category" to category, "province" to province,
            "address" to address, "jobType" to jobType, "salaryFrom" to salaryFrom, "salaryTo" to salaryTo,
            "quantity" to quantity, "deadline" to deadline, "experience" to experience, "education" to education,
            "skills" to skills, "description" to description, "requirements" to requirements,
            "benefits" to benefits, "contactName" to contactName, "contactEmail" to contactEmail,
            "contactPhone" to contactPhone
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_post_job)
        bindViews()
        bindActions()
        if (savedInstanceState == null) prefill()
    }

    private fun bindViews() {
        scroll = findViewById(R.id.post_scroll)
        title = findViewById(R.id.post_title)
        company = findViewById(R.id.post_company)
        category = findViewById(R.id.post_category)
        province = findViewById(R.id.post_province)
        address = findViewById(R.id.post_address)
        jobType = findViewById(R.id.post_job_type)
        workMode = findViewById(R.id.rg_post_work_mode)
        negotiable = findViewById(R.id.cb_post_negotiable)
        salaryFrom = findViewById(R.id.post_salary_from)
        salaryTo = findViewById(R.id.post_salary_to)
        quantity = findViewById(R.id.post_quantity)
        deadline = findViewById(R.id.post_deadline)
        experience = findViewById(R.id.post_experience)
        education = findViewById(R.id.post_education)
        skills = findViewById(R.id.post_skills)
        description = findViewById(R.id.post_description)
        requirements = findViewById(R.id.post_requirements)
        benefits = findViewById(R.id.post_benefits)
        contactName = findViewById(R.id.post_contact_name)
        contactEmail = findViewById(R.id.post_contact_email)
        contactPhone = findViewById(R.id.post_contact_phone)

        listOf(salaryFrom, salaryTo, quantity).forEach { it.editText.inputType = InputType.TYPE_CLASS_NUMBER }
    }

    private fun bindActions() {
        findViewById<View>(R.id.btn_post_back).setOnClickListener { finish() }
        findViewById<View>(R.id.tv_post_save_draft_top).setOnClickListener { saveDraft() }
        findViewById<View>(R.id.btn_post_draft).setOnClickListener { saveDraft() }
        findViewById<View>(R.id.btn_post_submit).setOnClickListener { submit() }

        category.onActionClick = { pickOption(category, R.array.job_category_options) }
        province.onActionClick = { pickOption(province, R.array.job_province_options) }
        jobType.onActionClick = { pickOption(jobType, R.array.job_type_options) }
        experience.onActionClick = { pickOption(experience, R.array.job_experience_options) }
        education.onActionClick = { pickOption(education, R.array.job_education_options) }
        deadline.onActionClick = { pickDeadline() }
        negotiable.setOnCheckedChangeListener { _, checked ->
            salaryFrom.setFieldEnabled(!checked)
            salaryTo.setFieldEnabled(!checked)
        }
    }

    /** Điền sẵn: nháp đã lưu (nếu có), không thì tên công ty / liên hệ từ Hồ sơ công ty. */
    private fun prefill() {
        val container = appContainer
        val userId = container.sessionManager.current()?.userId ?: return
        val draft = container.preferences.loadJobDraft(userId)
        if (draft.isNotEmpty()) {
            draftFields.forEach { (key, field) -> draft[key]?.let { field.text = it } }
            negotiable.isChecked = draft[KEY_NEGOTIABLE] == TRUE
            draft[KEY_WORK_MODE]?.toIntOrNull()?.let { workModeIdOf(it)?.let(workMode::check) }
            return
        }
        jobType.text = resources.getStringArray(R.array.job_type_options).first()
        quantity.text = DEFAULT_QUANTITY.toString()
        lifecycleScope.launch {
            val profile = container.companyRepository.observeMine().first()
            if (company.text.isEmpty()) company.text = profile.name
            if (address.text.isEmpty()) address.text = profile.address
            if (contactName.text.isEmpty()) contactName.text = profile.contactName
            if (contactEmail.text.isEmpty()) contactEmail.text = profile.email
            if (contactPhone.text.isEmpty()) contactPhone.text = profile.phone
        }
    }

    private fun saveDraft() {
        currentFocus?.hideKeyboard()
        val userId = appContainer.sessionManager.current()?.userId ?: return
        val values = draftFields.mapValues { it.value.text }.toMutableMap()
        values[KEY_NEGOTIABLE] = if (negotiable.isChecked) TRUE else ""
        values[KEY_WORK_MODE] = workModeIndex().toString()
        appContainer.preferences.saveJobDraft(userId, values)
        toast(R.string.post_draft_saved)
    }

    private fun submit() {
        currentFocus?.hideKeyboard()
        val firstInvalid = validate()
        if (firstInvalid != null) {
            scrollTo(firstInvalid)
            return
        }
        val mode = workModeIndex()
        val job = JobEntity(
            employerId = 0, // repository gán theo phiên đăng nhập
            title = title.text,
            company = company.text,
            location = province.text,
            salaryMin = if (negotiable.isChecked) 0 else million(salaryFrom.text),
            salaryMax = if (negotiable.isChecked) 0 else million(salaryTo.text),
            jobType = jobType.text,
            category = category.text,
            isRemote = mode != MODE_OFFICE,
            skills = skills.text.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            description = description.text,
            requirements = requirements.text,
            postedAt = System.currentTimeMillis(),
            status = JobStatus.PENDING,
            quantity = quantity.text.toIntOrNull()?.coerceAtLeast(1) ?: DEFAULT_QUANTITY,
            deadlineAt = CvDates.parse(deadline.text, CvDates.FULL_DATE) ?: 0,
            workAddress = address.text,
            experienceRequirement = experience.text,
            educationRequirement = education.text,
            benefits = benefits.text,
            contactName = contactName.text,
            contactEmail = contactEmail.text,
            contactPhone = contactPhone.text
        )
        val submitButton = findViewById<View>(R.id.btn_post_submit)
        submitButton.isEnabled = false
        lifecycleScope.launch {
            val id = appContainer.jobRepository.postJob(job)
            submitButton.isEnabled = true
            if (id > 0) {
                appContainer.sessionManager.current()?.let { appContainer.preferences.clearJobDraft(it.userId) }
                toast(R.string.post_submitted)
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    /** Kiểm tra ô bắt buộc và quan hệ giữa các ô; trả về ô lỗi đầu tiên. */
    private fun validate(): CvField? {
        var first: CvField? = null
        fun fail(field: CvField, messageRes: Int) {
            field.setError(getString(messageRes))
            if (first == null) first = field
        }
        listOf(title, company, category, province, jobType, skills, description).forEach {
            if (it.text.isBlank()) fail(it, R.string.post_error_required) else it.setError(null)
        }
        if (!negotiable.isChecked) {
            val from = salaryFrom.text.toLongOrNull()
            val to = salaryTo.text.toLongOrNull()
            if (from == null) fail(salaryFrom, R.string.post_error_required)
            if (from != null && to != null && to < from) fail(salaryTo, R.string.post_error_salary)
        }
        CvDates.parse(deadline.text, CvDates.FULL_DATE)?.let {
            if (it <= CvDates.todayUtcMillis()) fail(deadline, R.string.post_error_deadline)
        }
        if (contactEmail.text.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(contactEmail.text).matches()) {
            fail(contactEmail, R.string.post_error_email)
        }
        return first
    }

    private fun million(text: String): Long = (text.toLongOrNull() ?: 0) * MILLION

    private fun workModeIndex(): Int = when (workMode.checkedRadioButtonId) {
        R.id.rb_post_mode_remote -> MODE_REMOTE
        R.id.rb_post_mode_hybrid -> MODE_HYBRID
        else -> MODE_OFFICE
    }

    private fun workModeIdOf(index: Int): Int? = when (index) {
        MODE_OFFICE -> R.id.rb_post_mode_office
        MODE_REMOTE -> R.id.rb_post_mode_remote
        MODE_HYBRID -> R.id.rb_post_mode_hybrid
        else -> null
    }

    private fun pickOption(field: CvField, optionsRes: Int) {
        val options = resources.getStringArray(optionsRes)
        MaterialAlertDialogBuilder(this)
            .setTitle(field.labelText.removeSuffix(" *"))
            .setSingleChoiceItems(options, options.indexOf(field.text)) { dialog, which ->
                field.text = options[which]
                dialog.dismiss()
            }
            .show()
    }

    private fun pickDeadline() {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(R.string.post_pick_deadline)
            .apply { CvDates.parse(deadline.text, CvDates.FULL_DATE)?.let { setSelection(it) } }
            .build()
        picker.addOnPositiveButtonClickListener { deadline.text = CvDates.format(it, CvDates.FULL_DATE) }
        picker.show(supportFragmentManager, TAG_DATE_PICKER)
    }

    private fun scrollTo(target: View) {
        var y = 0
        var view: View = target
        while (view !== scroll) {
            y += view.top
            view = view.parent as? View ?: break
        }
        scroll.smoothScrollTo(0, (y - dp(16)).coerceAtLeast(0))
    }

    companion object {
        private const val MILLION = 1_000_000L
        private const val DEFAULT_QUANTITY = 1
        private const val MODE_OFFICE = 0
        private const val MODE_REMOTE = 1
        private const val MODE_HYBRID = 2
        private const val KEY_NEGOTIABLE = "negotiable"
        private const val KEY_WORK_MODE = "workMode"
        private const val TRUE = "1"
        private const val TAG_DATE_PICKER = "post_deadline_picker"

        fun newIntent(context: Context) = Intent(context, PostJobActivity::class.java)
    }
}
