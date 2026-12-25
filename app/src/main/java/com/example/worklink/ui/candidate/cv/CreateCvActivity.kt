package com.example.worklink.ui.candidate.cv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.CheckBox
import android.widget.LinearLayout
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
import com.example.worklink.databinding.ActivityCreateCvBinding
import com.example.worklink.databinding.ItemCvEducationBinding
import com.example.worklink.databinding.ItemCvExperienceBinding
import com.example.worklink.databinding.ItemCvSkillChipBinding

/** Ứng viên - Tạo CV (Figma "Ứng viên - Tạo CV"). Màn riêng, không nằm trong tab. */
class CreateCvActivity : BaseActivity() {

    private lateinit var binding: ActivityCreateCvBinding

    private val repository: CvRepository by lazy { appContainer.cvRepository }

    private val scroll: ScrollView get() = binding.cvScroll
    private val avatar: ShapeableImageView get() = binding.cvAvatar
    private val avatarInitials: TextView get() = binding.cvAvatarInitials

    private val cvName: CvField get() = binding.cvName
    private val fullName: CvField get() = binding.cvFullName
    private val birth: CvField get() = binding.cvBirth
    private val gender: CvField get() = binding.cvGender
    private val email: CvField get() = binding.cvEmail
    private val phone: CvField get() = binding.cvPhone
    private val address: CvField get() = binding.cvAddress
    private val website: CvField get() = binding.cvWebsite
    private val position: CvField get() = binding.cvPosition
    private val objective: CvField get() = binding.cvObjective
    private val skillInput: CvField get() = binding.cvSkillInput
    private val skillGroup: ChipGroup get() = binding.cvSkillGroup

    private val educationContainer: LinearLayout get() = binding.cvEducationContainer
    private val experienceContainer: LinearLayout get() = binding.cvExperienceContainer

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
        binding = ActivityCreateCvBinding.inflate(layoutInflater)
        setContentView(binding.root)

        bindActions()
        lifecycleScope.launch { bindDraft(repository.initialDraft()) }
    }

    // ---------------------------------------------------------------- khởi tạo

    private fun bindActions() {
        binding.btnCvBack.setOnClickListener { finish() }
        binding.tvCvSaveDraftTop.setOnClickListener { saveDraft() }
        binding.btnCvSaveDraft.setOnClickListener { saveDraft() }
        binding.btnCvSave.setOnClickListener { saveCv() }
        // Chưa có mục bổ sung trong Figma.
        binding.btnCvPreview.setOnClickListener { showPreview() }
        binding.btnAddSection.setOnClickListener { toast(R.string.auth_feature_wip) }

        binding.cvChatFab.apply {
            setUnreadCount(3) // số giả theo Figma
            setOnClickListener { toast(R.string.auth_feature_wip) }
        }

        binding.cvChangePhoto.setOnClickListener { pickImage.launch("image/*") }
        binding.btnCvUpload.setOnClickListener {
            pickCvFile.launch(CvFileReader.SUPPORTED_MIME_TYPES)
        }
        fullName.editText.doAfterTextChanged { updateInitials() }

        birth.onActionClick = { pickDate(birth, CvDates.FULL_DATE, R.string.cv_pick_birth) }
        gender.onActionClick = { pickOption(gender, R.array.cv_gender_options) }

        binding.btnAddEducation.setOnClickListener {
            val root = addEducation(CvEducation()).binding.root
            root.post { scrollTo(root) }
        }
        binding.btnAddExperience.setOnClickListener {
            val root = addExperience(CvExperience()).binding.root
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

    // ---------------------------------------------------------------- xem trước

    private fun showPreview() {
        currentFocus?.hideKeyboard()
        val draft = collectDraft()
        val empty = getString(R.string.cv_preview_empty)
        val message = getString(
            R.string.cv_preview_message,
            draft.title.ifBlank { empty },
            draft.fullName.ifBlank { empty },
            draft.targetPosition.ifBlank { empty },
            draft.email.ifBlank { empty },
            draft.phone.ifBlank { empty },
            draft.skills.joinToString(", ").ifBlank { empty },
            // Không đếm khối còn trống hoàn toàn
            draft.educations.count { it != CvEducation() },
            draft.experiences.count { it != CvExperience() }
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cv_preview_title)
            .setMessage(message)
            .setNegativeButton(R.string.cv_preview_continue, null)
            .setPositiveButton(R.string.cv_preview_save) { _, _ -> saveCv() }
            .show()
    }

    // ---------------------------------------------------------------- lưu

    private fun saveDraft() {
        currentFocus?.hideKeyboard()
        val draft = collectDraft()
        lifecycleScope.launch {
            when (val result = repository.saveDraft(draft)) {
                is CvResult.Success -> snack(R.string.cv_saved_draft)
                is CvResult.Failure -> snack(result.messageRes)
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
                is CvResult.Failure -> snack(result.messageRes)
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
        val progress = binding.pbCvUpload
        val button = binding.btnCvUpload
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
                    snack(R.string.cv_upload_done)
                    scroll.smoothScrollTo(0, 0)
                }
                CvFileReader.Result.Scanned -> snack(R.string.cv_upload_scanned)
                CvFileReader.Result.Unsupported -> snack(R.string.cv_upload_unsupported)
                CvFileReader.Result.Failed -> snack(R.string.cv_upload_failed)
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
        val item = ItemCvEducationBinding.inflate(layoutInflater, educationContainer, false)
        // Các khối dùng chung id con, không để hệ thống lưu / khôi phục theo id.
        item.root.isSaveFromParentEnabled = false
        val entry = EducationEntry(item)
        entry.degree.onActionClick = { pickOption(entry.degree, R.array.cv_degree_options) }
        entry.start.onActionClick = { pickDate(entry.start, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.end.onActionClick = { pickDate(entry.end, CvDates.MONTH_YEAR, R.string.cv_pick_month) }
        entry.write(data)
        educationContainer.addView(item.root)
        educationEntries += entry
        return entry
    }

    private fun addExperience(data: CvExperience): ExperienceEntry {
        val item = ItemCvExperienceBinding.inflate(layoutInflater, experienceContainer, false)
        item.root.isSaveFromParentEnabled = false
        val entry = ExperienceEntry(item)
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
        experienceContainer.addView(item.root)
        experienceEntries += entry
        return entry
    }

    /** Một khối Học vấn, giữ ViewBinding của item_cv_education. */
    private class EducationEntry(val binding: ItemCvEducationBinding) {
        val school: CvField get() = binding.eduSchool
        val major: CvField get() = binding.eduMajor
        val degree: CvField get() = binding.eduDegree
        val start: CvField get() = binding.eduStart
        val end: CvField get() = binding.eduEnd
        val description: CvField get() = binding.eduDesc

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

    /** Một khối Kinh nghiệm, giữ ViewBinding của item_cv_experience. */
    private class ExperienceEntry(val binding: ItemCvExperienceBinding) {
        val company: CvField get() = binding.expCompany
        val position: CvField get() = binding.expPosition
        val start: CvField get() = binding.expStart
        val end: CvField get() = binding.expEnd
        val current: CheckBox get() = binding.expCurrent
        val description: CvField get() = binding.expDesc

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
        val chip = ItemCvSkillChipBinding.inflate(layoutInflater, skillGroup, false).root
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