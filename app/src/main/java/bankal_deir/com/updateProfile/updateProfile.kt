package bankal_deir.com.updateProfile

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import bankal_deir.com.common.padForBarsAndKeyboard
import bankal_deir.com.common.say
import bankal_deir.com.databinding.ActivityUpdateProfileBinding
import bankal_deir.com.updateProfile.repository.AuthRepository
import bankal_deir.com.updateProfile.viewmodel.updateViewModel
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class updateProfile : AppCompatActivity() {
    private lateinit var binding: ActivityUpdateProfileBinding
    private lateinit var viewModel: updateViewModel
    private var newPhoto: Uri? = null

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            newPhoto = uri
            showPhoto(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityUpdateProfileBinding.inflate(layoutInflater)
        hideSystemBars()
        setContentView(binding.root)
        padForBarsAndKeyboard(binding.root)
        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = updateViewModel(AuthRepository()) as T
        })[updateViewModel::class.java]

        binding.backEdit.setOnClickListener { finish() }
        binding.portrait.setOnClickListener {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        binding.btnSaveUpdate.setOnClickListener { save() }
        listOf(binding.edtFirstNameUpdate, binding.edtLastNameUpdate).forEach {
            it.doAfterTextChanged {
                binding.updateError.say(null)
                showInitials()
            }
        }
        viewModel.uploadImageResult.observe(this) { result ->
            result.onSuccess { finish() }.onFailure {
                busy(false)
                binding.updateError.say("Your details were saved, but the photo wasn't. Try again.")
            }
        }
        if (savedInstanceState == null) load()
    }

    private fun load() {
        val uid = FirebaseAuth.getInstance().uid ?: return
        FirebaseDatabase.getInstance().getReference("users").child(uid).get().addOnSuccessListener { user ->
            if (isDestroyed) return@addOnSuccessListener
            fun text(key: String) = user.child(key).value?.toString().orEmpty()
            binding.edtFirstNameUpdate.setText(text("firstName"))
            binding.edtLastNameUpdate.setText(text("lastName"))
            binding.edtPhoneNumberUpdate.setText(text("phoneNumber"))
            binding.txtEmail.text = text("email")
            binding.txtEmail.visibility = if (text("email").isEmpty()) View.GONE else View.VISIBLE
            if (newPhoto == null && text("profileImageUrl").isNotEmpty()) showPhoto(text("profileImageUrl"))
        }.addOnFailureListener {
            Log.e("EditProfile", "Could not load details", it)
            if (!isDestroyed) binding.updateError.say("Couldn't load your details. Check your connection.")
        }
    }

    private fun showPhoto(source: Any) {
        Glide.with(this).load(source).into(binding.profileImage)
    }

    private fun showInitials() {
        binding.txtInitials.text = listOf(binding.edtFirstNameUpdate, binding.edtLastNameUpdate)
            .joinToString("") { it.text.toString().trim().take(1) }.uppercase()
    }

    private fun save() {
        val first = binding.edtFirstNameUpdate.text.toString().trim()
        val last = binding.edtLastNameUpdate.text.toString().trim()
        if (first.isEmpty()) return binding.updateError.say("Enter your first name.", binding.edtFirstNameUpdate)
        if (last.isEmpty()) return binding.updateError.say("Enter your last name.", binding.edtLastNameUpdate)
        busy(true)
        viewModel.updateProfile(first, last, binding.edtPhoneNumberUpdate.text.toString().trim())
            .observe(this) { result ->
                result.onSuccess {
                    val photo = newPhoto
                    if (photo == null) finish() else viewModel.uploadProfileImage(photo)
                }.onFailure {
                    Log.e("EditProfile", "Save failed", it)
                    busy(false)
                    binding.updateError.say("Your changes weren't saved. Try again.")
                }
            }
    }

    private fun busy(yes: Boolean) {
        binding.btnSaveUpdate.isEnabled = !yes
        binding.btnSaveUpdate.text = if (yes) "Saving…" else "Save"
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
