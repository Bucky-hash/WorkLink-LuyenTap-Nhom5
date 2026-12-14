package com.example.worklink.ui.employer.company

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.data.model.CompanyProfile
import com.example.worklink.data.repository.CompanyRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import com.example.worklink.databinding.ActivityCompanyProfileBinding
import com.example.worklink.databinding.ItemDetailRowBinding
import com.example.worklink.databinding.DialogCompanyEditBinding
import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData

class CompanyProfileViewModel(private val repository: CompanyRepository) : ViewModel() {
    val profile: LiveData<CompanyProfile> = repository.observeMine()
        .asLiveData()

    fun save(profile: CompanyProfile) {
        viewModelScope.launch { repository.saveMine(profile) }
    }
}

/** Hồ sơ công ty (Figma "Nhà tuyển dụng - Hồ sơ công ty"): bảng companies, sửa qua hộp thoại. */
class CompanyProfileActivity : BaseActivity() {

    private lateinit var binding: ActivityCompanyProfileBinding

    private val viewModel by lazy {
        val repo = appContainer.companyRepository
        ViewModelProvider(this, simpleViewModelFactory { CompanyProfileViewModel(repo) })[CompanyProfileViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCompanyProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnCompanyBack.setOnClickListener { finish() }
        binding.btnCompanyEdit.setOnClickListener { viewModel.profile.value?.let(::showEdit) }

        // Activity là LifecycleOwner: observe(this) tự dừng khi màn hình STOPPED (Lecture 8).
        viewModel.profile.observe(this) { render(it) }
    }

    private fun render(p: CompanyProfile) {
        val notUpdated = getString(R.string.common_not_updated)
        binding.tvCompanyInitials.text =
            p.name.split(' ').filter { it.isNotBlank() }.take(3).joinToString("") { it.first().uppercase() }
        binding.tvCompanyName.text = p.name.ifBlank { notUpdated }
        binding.tvCompanyIndustry.text = p.industry.ifBlank { notUpdated }
        binding.tvCompanySize.text = p.size.ifBlank { notUpdated }
        binding.tvCompanyDescription.text = p.description.ifBlank { notUpdated }

        val contact = binding.llCompanyContact
        contact.removeAllViews()
        listOf(
            R.string.company_label_address to p.address,
            R.string.company_label_contact to p.contactName,
            R.string.company_label_email to p.email,
            R.string.company_label_phone to p.phone,
            R.string.company_label_website to p.website
        ).forEach { (label, value) ->
            val row = ItemDetailRowBinding.inflate(layoutInflater, contact, false)
            row.tvDetailLabel.setText(label)
            row.tvDetailValue.text = value.ifBlank { notUpdated }
            contact.addView(row.root)
        }
    }

    private fun showEdit(p: CompanyProfile) {
        val dialogBinding = DialogCompanyEditBinding.inflate(layoutInflater)
        fun field(input: TextInputEditText, value: String) = input.apply { setText(value) }
        val name = field(dialogBinding.etCompanyName, p.name)
        val industry = field(dialogBinding.etCompanyIndustry, p.industry)
        val size = field(dialogBinding.etCompanySize, p.size)
        val description = field(dialogBinding.etCompanyDescription, p.description)
        val address = field(dialogBinding.etCompanyAddress, p.address)
        val contactName = field(dialogBinding.etCompanyContact, p.contactName)
        val email = field(dialogBinding.etCompanyEmail, p.email)
        val phone = field(dialogBinding.etCompanyPhone, p.phone)
        val website = field(dialogBinding.etCompanyWebsite, p.website)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.company_edit)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.common_cancel, null)
            .setPositiveButton(R.string.common_save, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                if (name.text.isNullOrBlank()) {
                    name.error = getString(R.string.post_error_required)
                    return@setOnClickListener
                }
                fun TextInputEditText.value() = text?.toString().orEmpty()
                viewModel.save(
                    p.copy(
                        name = name.value(), industry = industry.value(), size = size.value(),
                        description = description.value(), address = address.value(), contactName = contactName.value(),
                        email = email.value(), phone = phone.value(), website = website.value()
                    )
                )
                snack(R.string.company_saved)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    companion object {
        fun newIntent(context: Context) = Intent(context, CompanyProfileActivity::class.java)
    }
}
