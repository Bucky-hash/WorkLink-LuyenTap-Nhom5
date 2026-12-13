package com.example.worklink.ui.employer.company

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.example.worklink.R
import com.example.worklink.appContainer
import com.example.worklink.core.base.BaseActivity
import com.example.worklink.core.ext.simpleViewModelFactory
import com.example.worklink.core.ext.toast
import com.example.worklink.data.model.CompanyProfile
import com.example.worklink.data.repository.CompanyRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CompanyProfileViewModel(private val repository: CompanyRepository) : ViewModel() {
    val profile: StateFlow<CompanyProfile?> = repository.observeMine()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(profile: CompanyProfile) {
        viewModelScope.launch { repository.saveMine(profile) }
    }
}

/** Hồ sơ công ty (Figma "Nhà tuyển dụng - Hồ sơ công ty"): bảng companies, sửa qua hộp thoại. */
class CompanyProfileActivity : BaseActivity() {

    private val viewModel by lazy {
        val repo = appContainer.companyRepository
        ViewModelProvider(this, simpleViewModelFactory { CompanyProfileViewModel(repo) })[CompanyProfileViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_company_profile)
        findViewById<View>(R.id.btn_company_back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_company_edit).setOnClickListener { viewModel.profile.value?.let(::showEdit) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.profile.collect { it?.let(::render) }
            }
        }
    }

    private fun render(p: CompanyProfile) {
        val notUpdated = getString(R.string.common_not_updated)
        findViewById<TextView>(R.id.tv_company_initials).text =
            p.name.split(' ').filter { it.isNotBlank() }.take(3).joinToString("") { it.first().uppercase() }
        findViewById<TextView>(R.id.tv_company_name).text = p.name.ifBlank { notUpdated }
        findViewById<TextView>(R.id.tv_company_industry).text = p.industry.ifBlank { notUpdated }
        findViewById<TextView>(R.id.tv_company_size).text = p.size.ifBlank { notUpdated }
        findViewById<TextView>(R.id.tv_company_description).text = p.description.ifBlank { notUpdated }

        val contact = findViewById<LinearLayout>(R.id.ll_company_contact)
        contact.removeAllViews()
        listOf(
            R.string.company_label_address to p.address,
            R.string.company_label_contact to p.contactName,
            R.string.company_label_email to p.email,
            R.string.company_label_phone to p.phone,
            R.string.company_label_website to p.website
        ).forEach { (label, value) ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_detail_row, contact, false)
            row.findViewById<TextView>(R.id.tv_detail_label).setText(label)
            row.findViewById<TextView>(R.id.tv_detail_value).text = value.ifBlank { notUpdated }
            contact.addView(row)
        }
    }

    private fun showEdit(p: CompanyProfile) {
        val content = layoutInflater.inflate(R.layout.dialog_company_edit, null)
        fun field(id: Int, value: String) = content.findViewById<TextInputEditText>(id).apply { setText(value) }
        val name = field(R.id.et_company_name, p.name)
        val industry = field(R.id.et_company_industry, p.industry)
        val size = field(R.id.et_company_size, p.size)
        val description = field(R.id.et_company_description, p.description)
        val address = field(R.id.et_company_address, p.address)
        val contactName = field(R.id.et_company_contact, p.contactName)
        val email = field(R.id.et_company_email, p.email)
        val phone = field(R.id.et_company_phone, p.phone)
        val website = field(R.id.et_company_website, p.website)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.company_edit)
            .setView(content)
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
                toast(R.string.company_saved)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    companion object {
        fun newIntent(context: Context) = Intent(context, CompanyProfileActivity::class.java)
    }
}
