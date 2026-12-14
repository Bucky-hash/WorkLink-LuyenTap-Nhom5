package com.example.worklink.ui.candidate.cv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.children
import androidx.core.widget.doAfterTextChanged
import com.example.worklink.R
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.dp
import com.example.worklink.core.ext.hideKeyboard
import com.example.worklink.core.ext.toast
import com.example.worklink.core.ui.ChatFab
import androidx.lifecycle.lifecycleScope
import com.example.worklink.appContainer
import com.example.worklink.data.model.CvDraft
import com.example.worklink.data.model.CvEducation
import com.example.worklink.data.model.CvExperience
import com.example.worklink.data.cvparse.CvFileReader
import com.example.worklink.data.cvparse.CvTextParser
import com.example.worklink.data.model.CvResult
import com.example.worklink.data.repository.CvRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import com.example.worklink.ui.candidate.CandidateMainActivity
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView

/** Ứng viên - Tạo CV (Figma "Ứng viên - Tạo CV"). Màn riêng, không nằm trong tab. */
class CreateCvActivity : BaseActivity() {

    private val repository: CvRepository by lazy { appContainer.cvRepository }

    private lateinit var scroll: ScrollView
    private lateinit var avatar: ShapeableImageView
    private lateinit var avatarInitials: TextView

    private lateinit var cvName: CvField
    private lateinit var fullName: CvField
    private lateinit var birth: CvField
    private lateinit var gender: CvField
    private lateinit var email: CvField
    private lateinit var phone: CvField
    private lateinit var address: CvField
    private lateinit var website: CvField
    private lateinit var position: CvField
    private lateinit var objective: CvField
    private lateinit var skillInput: CvField
    private lateinit var skillGroup: ChipGroup

    private lateinit var educationContainer: LinearLayout
    private lateinit var experienceContainer: LinearLayout

    private val educationEntries = mutableListOf<EducationEntry>()
    private val experienceEntries = mutableListOf<ExperienceEntry>()

    private var avatarUri: String? = null

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) onImagePicked(uri)
        }

    /** D1: chọn file CV (PDF / DOCX) để tự điền form. */
    private val pickCvFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) confirmFillFromCv(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_cv)

        bindViews()
        bindActions()
        lifecycleScope.launch { bindDraft(repository.initialDraft()) }
    }

    // ---------------------------------------------------------------- khởi tạo

    private fun bindViews() {
        scroll = findViewById(R.id.cv_scroll)
        avatar = findViewById(R.id.cv_avatar)
        avatarInitials = findViewById(R.id.cv_avatar_initials)

        cvName = findViewById(R.id.cv_name)
        fullName = findViewById(R.id.cv_full_name)
        birth = findViewById(R.id.cv_birth)
        gender = findViewById(R.id.cv_gender)
        email = findViewById(R.id.cv_email)
        phone = findViewById(R.id.cv_phone)
        address = findViewById(R.id.cv_address)
        website = findViewById(R.id.cv_website)
        position = findViewById(R.id.cv_position)
        objective = findViewById(R.id.cv_objective)
        skillInput = findViewById(R.id.cv_skill_input)
        skillGroup = findViewById(R.id.cv_skill_group)
        educationContainer = findViewById(R.id.cv_education_container)
        experienceContainer = findViewById(R.id.cv_experience_container)
    }

    private fun bindActions() {
        findViewById<View>(R.id.btn_cv_back).setOnClickListener { finish() }
        findViewById<View>(R.id.tv_cv_save_draft_top).setOnClickListener { saveDraft() }
        findViewById<View>(R.id.btn_cv_save_draft).setOnClickListener { saveDraft() }
        findViewById<View>(R.id.btn_cv_save).setOnClickListener { saveCv() }
        // Chưa có màn xem trước / mục bổ sung trong Figma.
        findViewById<View>(R.id.btn_cv_preview).setOnClickListener { toast(R.string.auth_feature_wip) }
        findViewById<View>(R.id.btn_add_section).setOnClickListener { toast(R.string.auth_feature_wip) }

        findViewById<ChatFab>(R.id.cv_chat_fab).apply {
            setUnreadCount(3) // số giả theo Figma
            setOnClickListener { toast(R.string.auth_feature_wip) }
        }

        findViewById<View>(R.id.cv_change_photo).setOnClickListener { pickImage.launch("image/*") }
        findViewById<View>(R.id.btn_cv_upload).setOnClickListener {
            pickCvFile.launch(CvFileReader.SUPPORTED_MIME_TYPES)
        }
        fullName.editText.doAfterTextChanged { updateInitials() }

        birth.onActionClick = { pickDate(birth, CvDates.FULL_DATE, R.string.cv_pick_birth) }
        gender.onActionClick = { pickOption(gender, R.array.cv_gender_options) }

        findViewById<View>(R.id.btn_add_education).setOnClickListener {
            val root = addEducation(CvEducation()).root
            root.post { scrollTo(root) }
        }
        findViewById<View>(R.id.btn_add_experience).setOnClickListener {
            val root = addExperience(CvExperience()).root
            root.post { scrollTo(root) }
        }

        skillInput.onActionClick = { addSkill(skillInput.text) }
        skillInput.editText.imeOptions = EditorInfo.IME_ACTION_DONE
        skillInput.editText.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addSkill(skillInput.text)
                true
            } else {
                false
            }
        }
    }

    // ---------------------------------------------------------------- đổ / đọc dữ liệu

    private fun bindDraft(draft: CvDraft) {
        cvName.text = draft.title
        fullName.text = draft.fullName
        birth.text = draft.birthDate
        gender.text = draft.gender
        email.text = draft.email
        phone.text = draft.phone
        address.text = draft.address
        website.text = draft.website
        position.text = draft.targetPosition
        objective.text = draft.careerObjective

        avatarUri = draft.avatarUri
        showAvatar(draft.avatarUri)
        updateInitials()

        educationContainer.removeAllViews()
        educationEntries.clear()
        draft.educations.forEach { addEducation(it) }

        experienceContainer.removeAllViews()
        experienceEntries.clear()
        draft.experiences.forEach { addExperience(it) }

        skillGroup.removeAllViews()
        draft.skills.forEach { addSkillChip(it) }
    }

    private fun collectDraft() = CvDraft(
        title = cvName.text,
        fullName = fullName.text,
        birthDate = birth.text,
        gender = gender.text,
        email = email.text,
        phone = phone.text,
        address = address.text,
        website = website.text,
        targetPosition = position.text,
        careerObjective = objective.text,
        avatarUri = avatarUri,
        educations = educationEntries.map { it.read() },
        experiences = experienceEntries.map { it.read() },
        skills = skillGroup.children.filterIsInstance<Chip>().map { it.text.toString() }.toList()
    )

    // ---------------------------------------------------------------- lưu

    private fun saveDraft() {
        currentFocus?.hideKeyboard()
        val draft = collectDraft()
        lifecycleScope.launch {
            when (val result = repository.saveDraft(draft)) {
                is CvResult.Success -> toast(R.string.cv_saved_draft)
                is CvResult.Failure -> toast(result.messageRes)
            }
        }
    }

    private fun saveCv() {
        currentFocus?.hideKeyboard()
        val firstInvalid = validate()
        if (firstInvalid != null) {
            scrollTo(firstInvalid)
            return
        }
        val draft = collectDraft()
        lifecycleScope.launch {
            when (val result = repository.saveCv(draft)) {
                is CvResult.Success -> {
                    toast(R.string.cv_saved)
                    if (intent.getBooleanExtra(EXTRA_FINISH_ON_SAVE, false)) {
                        finish()
                        return@launch
                    }
                    startActivity(
                        Intent(this@CreateCvActivity, CandidateMainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
                is CvResult.Failure -> toast(result.messageRes)
            }
        }
    }

    /** Kiểm tra các ô có dấu *; trả về ô lỗi đầu tiên (từ trên xuống) hoặc null nếu hợp lệ. */
    private fun validate(): CvField? {
        var first: CvField? = null

        fun check(field: CvField, extra: ((String) -> Int?)? = null) {
            val value = field.text
            val error = if (value.isBlank()) R.string.cv_error_required else extra?.invoke(value)
            field.setError(error?.let { getString(it) })
            if (error != null && first == null) first = field
        }

        fun fail(field: CvField, messageRes: Int) {
            field.setError(getString(messageRes))
            if (first == null) first = field
        }

        check(cvName)
        check(fullName)
        // Ngày sinh (không bắt buộc) không được ở tương lai.
        CvDates.parse(birth.text, CvDates.FULL_DATE)?.let { millis ->
            if (millis > CvDates.todayUtcMillis()) fail(birth, R.string.cv_error_birth_future)
        }
        check(email) { value ->
            if (Patterns.EMAIL_ADDRESS.matcher(value).matches()) null else R.string.auth_error_email_invalid
        }
        check(phone) { value ->
            if (value.count { it.isDigit() } in 9..15) null else R.string.cv_error_phone_invalid
        }
        // Website (nếu có) phải là URL hợp lệ.
        if (website.text.isNotEmpty() && !Patterns.WEB_URL.matcher(website.text).matches()) {
            fail(website, R.string.cv_error_website_invalid)
        }
        check(position)
        educationEntries.forEach {
            check(it.school)
            check(it.major)
            if (isEndBeforeStart(it.start.text, it.end.text)) fail(it.end, R.string.cv_error_end_before_start)
        }
        experienceEntries.forEach {
            check(it.company)
            check(it.position)
            if (!it.current.isChecked && isEndBeforeStart(it.start.text, it.end.text)) {
                fail(it.end, R.string.cv_error_end_before_start)
            }
        }
        return first
    }

    /** Cả hai ô đều có tháng/năm hợp lệ và kết thúc < bắt đầu. Thiếu một ô thì không báo lỗi. */
    private fun isEndBeforeStart(start: String, end: String): Boolean {
        val startMillis = CvDates.parse(start, CvDates.MONTH_YEAR) ?: return false
        val endMillis = CvDates.parse(end, CvDates.MONTH_YEAR) ?: return false
        return endMillis < startMillis
    }

    private fun scrollTo(target: View) {
        var y = 0
        var view: View = target
        while (view !== scroll) {
            y += view.top
            view = view.parent as? View ?: break
        }
        scroll.smoothScrollTo(0, (y - dp(16)).coerceAtLeast(0))
        if (target is CvField) target.requestFocus()
    }

    // ---------------------------------------------------------------- ảnh đại diện

    /**
     * A8: URI của GetContent chỉ dùng được tạm thời (mất quyền khi app bị kill), nên chép ảnh vào
     * filesDir/avatars và lưu đường dẫn file.
     */
    private fun onImagePicked(uri: Uri) {
        val type = contentResolver.getType(uri)
        if (type != "image/jpeg" && type != "image/png") {
            toast(R.string.cv_error_photo_type)
            return
        }
        val size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        if (size > MAX_PHOTO_BYTES) {
            toast(R.string.cv_error_photo_size)
            return
        }
        val extension = if (type == "image/png") "png" else "jpg"
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    val dir = File(filesDir, AVATAR_DIR).apply { mkdirs() }
                    val target = File(dir, "avatar_${System.currentTimeMillis()}.$extension")
                    contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@withContext null
                    // Xóa ảnh cũ do màn này chép vào trước đó.
                    avatarUri?.let { old -> File(old).takeIf { it.parentFile == dir && it != target }?.delete() }
                    target.absolutePath
                } catch (e: java.io.IOException) {
                    null
                }
            }
            if (saved == null) {
                toast(R.string.cv_error_photo_copy)
            } else {
                avatarUri = saved
                showAvatar(saved)
            }
        }
    }

    /** Hiện ảnh từ đường dẫn file (bản mới) hoặc URI (dữ liệu cũ). Không có / mất file thì hiện chữ viết tắt. */
    private fun showAvatar(pathOrUri: String?) {
        val uri = when {
            pathOrUri.isNullOrEmpty() -> null
            pathOrUri.startsWith("/") -> File(pathOrUri).takeIf { it.exists() }?.let { Uri.fromFile(it) }
            else -> Uri.parse(pathOrUri)
        }
        if (uri == null) {
            avatar.setImageDrawable(null)
            avatarInitials.visibility = View.VISIBLE
        } else {
            avatar.setImageURI(uri)
            avatarInitials.visibility = View.GONE
        }
    }

    // ---------------------------------------------------------------- D1: tải CV lên, tự điền form

    private fun confirmFillFromCv(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cv_upload_confirm_title)
            .setMessage(R.string.cv_upload_confirm_message)
            .setNegativeButton(R.string.cv_upload_cancel, null)
            .setPositiveButton(R.string.cv_upload_confirm_ok) { _, _ -> fillFromCv(uri) }
            .show()
    }

    private fun fillFromCv(uri: Uri) {
        val progress = findViewById<ProgressBar>(R.id.pb_cv_upload)
        val button = findViewById<View>(R.id.btn_cv_upload)
        progress.visibility = View.VISIBLE
        button.isEnabled = false
        lifecycleScope.launch {
            val result = CvFileReader(this@CreateCvActivity).read(uri)
            progress.visibility = View.GONE
            button.isEnabled = true
            when (result) {
                is CvFileReader.Result.Text -> {
                    val parsed = withContext(Dispatchers.Default) { CvTextParser.parse(result.text) }
                    // Giữ ảnh đại diện và tên CV đang có nếu CV không cho thông tin đó.
                    bindDraft(parsed.copy(avatarUri = avatarUri, title = parsed.title.ifEmpty { cvName.text }))
                    toast(R.string.cv_upload_done)
                    scroll.smoothScrollTo(0, 0)
                }
                CvFileReader.Result.Scanned -> toast(R.string.cv_upload_scanned)
                CvFileReader.Result.Unsupported -> toast(R.string.cv_upload_unsupported)
                CvFileReader.Result.Failed -> toast(R.string.cv_upload_failed)
            }
        }
    }

    /** Chữ viết tắt: chữ cái đầu của tối đa 3 từ trong họ tên (Trương Văn Chiến -> TVC). */
    private fun updateInitials() {
        val letters = fullName.text.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(3)
            .map { it.first().uppercaseChar() }
        avatarInitials.text = if (letters.isEmpty()) "CV" else letters.joinToString("")
    }

    // ---------------------------------------------------------------- chọn ngày / lựa chọn

    private fun pickDate(field: CvField, pattern: String, titleRes: Int) {
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(titleRes)
            .apply { CvDates.parse(field.text, pattern)?.let { setSelection(it) } }
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            field.text = CvDates.format(millis, pattern)
        }
        picker.show(supportFragmentManager, TAG_DATE_PICKER)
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

    // ---------------------------------------------------------------- học vấn / kinh nghiệm

    private fun addEducation(data: CvEducation): EducationEntry {
        val root = layoutInflater.inflate(R.layout.item_cv_education, educationContainer, false)
        // Các khối dùng chung id con, không để hệ thống lưu / khôi phục theo id.
        root.isSaveFromParentEnabled = false
        val entry = EducationEntry(root)
        entry.degree.onActionClick = { pickOption(entry.degree, R.array.cv_degree_options) }
        entry.start.onActionClick = { pickDate(entry.start, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.end.onActionClick = { pickDate(entry.end, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.write(data)
        educationContainer.addView(root)
        educationEntries += entry
        return entry
    }

    private fun addExperience(data: CvExperience): ExperienceEntry {
        val root = layoutInflater.inflate(R.layout.item_cv_experience, experienceContainer, false)
        root.isSaveFromParentEnabled = false
        val entry = ExperienceEntry(root)
        entry.start.onActionClick = { pickDate(entry.start, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.end.onActionClick = { pickDate(entry.end, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.current.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                entry.end.text = getString(R.string.cv_current)
                entry.end.setFieldEnabled(false)
            } else {
                if (entry.end.text == getString(R.string.cv_current)) entry.end.text = ""
                entry.end.setFieldEnabled(true)
            }
        }
        entry.write(data)
        experienceContainer.addView(root)
        experienceEntries += entry
        return entry
    }

    private class EducationEntry(val root: View) {
        val school: CvField = root.findViewById(R.id.edu_school)
        val major: CvField = root.findViewById(R.id.edu_major)
        val degree: CvField = root.findViewById(R.id.edu_degree)
        val start: CvField = root.findViewById(R.id.edu_start)
        val end: CvField = root.findViewById(R.id.edu_end)
        val description: CvField = root.findViewById(R.id.edu_desc)

        fun write(data: CvEducation) {
            school.text = data.school
            major.text = data.major
            degree.text = data.degree
            start.text = data.start
            end.text = data.end
            description.text = data.description
        }

        fun read() = CvEducation(
            school = school.text,
            major = major.text,
            degree = degree.text,
            start = start.text,
            end = end.text,
            description = description.text
        )
    }

    private class ExperienceEntry(val root: View) {
        val company: CvField = root.findViewById(R.id.exp_company)
        val position: CvField = root.findViewById(R.id.exp_position)
        val start: CvField = root.findViewById(R.id.exp_start)
        val end: CvField = root.findViewById(R.id.exp_end)
        val current: CheckBox = root.findViewById(R.id.exp_current)
        val description: CvField = root.findViewById(R.id.exp_desc)

        fun write(data: CvExperience) {
            company.text = data.company
            position.text = data.position
            start.text = data.start
            description.text = data.description
            end.text = data.end
            // Đặt sau cùng: bật "đang làm việc" sẽ tự điền "Hiện tại" và khóa ô Kết thúc.
            current.isChecked = data.isCurrent
        }

        fun read() = CvExperience(
            company = company.text,
            position = position.text,
            start = start.text,
            end = if (current.isChecked) "" else end.text,
            isCurrent = current.isChecked,
            description = description.text
        )
    }

    // ---------------------------------------------------------------- kỹ năng

    private fun addSkill(raw: String) {
        val skill = raw.trim()
        if (skill.isEmpty()) return
        val exists = skillGroup.children.filterIsInstance<Chip>()
            .any { it.text.toString().equals(skill, ignoreCase = true) }
        if (!exists) addSkillChip(skill)
        skillInput.text = ""
    }

    private fun addSkillChip(skill: String) {
        val chip = layoutInflater.inflate(R.layout.item_cv_skill_chip, skillGroup, false) as Chip
        chip.text = skill
        chip.closeIconContentDescription = getString(R.string.cd_remove_skill, skill)
        chip.setOnCloseIconClickListener { skillGroup.removeView(chip) }
        skillGroup.addView(chip)
    }

    companion object {
        private const val MAX_PHOTO_BYTES = 5L * 1024 * 1024
        private const val TAG_DATE_PICKER = "cv_date_picker"
        private const val AVATAR_DIR = "avatars"
        private const val EXTRA_FINISH_ON_SAVE = "finish_on_save"

        /**
         * Mở từ màn khác (Tài khoản, Chi tiết việc làm): lưu xong thì đóng màn, quay lại màn trước.
         * Luồng Đăng ký mở không kèm cờ này: lưu xong vào màn chính của Ứng viên.
         */
        fun newIntent(context: android.content.Context) =
            Intent(context, CreateCvActivity::class.java).putExtra(EXTRA_FINISH_ON_SAVE, true)
    }
}
