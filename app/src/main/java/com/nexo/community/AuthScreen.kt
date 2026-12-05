
package com.nexo.community

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.google.i18n.phonenumbers.PhoneNumberUtil
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.Period
import java.util.Locale

private const val NEXO_REDIRECT_URL =
    "com.nexo.community://login-callback"

private const val NEXO_AVAILABILITY_URL =
    "https://ruerfdxpbywfyqtgzopi.supabase.co/functions/v1/nexo-registration-check"

// Keep the same public publishable/anon key used in SupabaseClient.kt.
// Never put a service-role key here.
private const val NEXO_PUBLIC_KEY =
    "sb_publishable_gJ-hFFeg5VaKAU6dFUn_GQ_JuUFbHvK"

private data class NexoCountry(
    val region: String,
    val name: String,
    val callingCode: String
)

private data class AvailabilityResult(
    val emailTaken: Boolean = false,
    val mobileTaken: Boolean = false,
    val error: String? = null
)

private suspend fun checkNexoRegistrationAvailability(
    email: String,
    mobile: String
): AvailabilityResult = withContext(Dispatchers.IO) {

    var connection: HttpURLConnection? = null

    try {
        if (
            NEXO_PUBLIC_KEY ==
            "PASTE_YOUR_EXISTING_PUBLISHABLE_KEY_HERE"
        ) {
            return@withContext AvailabilityResult(
                error = "Add your existing Supabase public key in AuthScreen.kt first."
            )
        }

        connection = (URL(NEXO_AVAILABILITY_URL)
            .openConnection() as HttpURLConnection).apply {

            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true

            setRequestProperty(
                "Content-Type",
                "application/json"
            )

            setRequestProperty(
                "apikey",
                NEXO_PUBLIC_KEY
            )
        }

        val requestBody = JSONObject().apply {
            put("email", email.trim().lowercase(Locale.ROOT))
            put("mobile", mobile.trim())
        }

        connection.outputStream.use { output ->
            output.write(
                requestBody.toString().toByteArray(Charsets.UTF_8)
            )
        }

        val statusCode = connection.responseCode

        val responseText = (
            if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
        )?.bufferedReader()?.use { it.readText() } ?: ""

        val response = JSONObject(responseText)

        if (statusCode == 429) {
            return@withContext AvailabilityResult(
                error = "Too many checks. Please wait a minute and try again."
            )
        }

        if (statusCode !in 200..299) {
            return@withContext AvailabilityResult(
                error = response.optString(
                    "error",
                    "Could not check registration availability. Please try again."
                )
            )
        }

        AvailabilityResult(
            emailTaken = response.optBoolean("email_taken"),
            mobileTaken = response.optBoolean("mobile_taken")
        )

    } catch (e: Exception) {
        AvailabilityResult(
            error = "Unable to check email and mobile availability. Check your internet connection and try again."
        )
    } finally {
        connection?.disconnect()
    }
}

private fun detectPhoneCountry(context: Context): String {
    val supported = Locale.getISOCountries().toSet()

    val manager = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE)
                as? TelephonyManager
    }.getOrNull()

    val networkCountry = runCatching {
        manager?.networkCountryIso?.uppercase(Locale.ROOT)
    }.getOrNull()

    val simCountry = runCatching {
        manager?.simCountryIso?.uppercase(Locale.ROOT)
    }.getOrNull()

    val deviceCountry = Locale.getDefault()
        .country.uppercase(Locale.ROOT)

    return listOf(
        networkCountry,
        simCountry,
        deviceCountry,
        "BD"
    ).firstOrNull {
        !it.isNullOrBlank() && it in supported
    } ?: "BD"
}

private fun validPersonName(value: String): Boolean {
    return value.matches(Regex("^[A-Za-z][A-Za-z '-]*$"))
}

private fun validEmail(value: String): Boolean {
    return android.util.Patterns.EMAIL_ADDRESS
        .matcher(value.trim())
        .matches()
}

private fun validateDateOfBirth(
    year: String,
    month: String,
    day: String
): String? {
    return try {
        if (
            year.length != 4 ||
            month.length !in 1..2 ||
            day.length !in 1..2
        ) {
            return "Enter your complete date of birth."
        }

        val dob = LocalDate.of(
            year.toInt(),
            month.toInt(),
            day.toInt()
        )

        val today = LocalDate.now()

        if (dob.isAfter(today)) {
            return "Date of birth cannot be in the future."
        }

        val age = Period.between(dob, today).years

        if (age < 13) {
            return "You must be at least 13 years old to register."
        }

        if (age > 120) {
            return "Please enter a valid date of birth."
        }

        null
    } catch (_: Exception) {
        "Please enter a valid date of birth."
    }
}

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    onSwitchSavedAccount: (String) -> Unit = {}
) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phoneUtil = remember { PhoneNumberUtil.getInstance() }

    var legalDocument by remember {
        mutableStateOf<String?>(null)
    }

    // Separate Forgot Password screen state.
    var showForgotPassword by remember {
        mutableStateOf(false)
    }

    var recoveryIdentifier by remember {
        mutableStateOf("")
    }

    val countries = remember {
        Locale.getISOCountries()
            .mapNotNull { region ->
                val name = Locale("", region)
                    .getDisplayCountry(Locale.ENGLISH)

                val code =
                    phoneUtil.getCountryCodeForRegion(region)

                if (name.isBlank() || code <= 0) {
                    null
                } else {
                    NexoCountry(
                        region = region,
                        name = name,
                        callingCode = "+$code"
                    )
                }
            }
            .distinctBy { it.region }
            .sortedBy { it.name }
    }

    var selectedRegion by remember {
        mutableStateOf(detectPhoneCountry(context))
    }

    val selectedCountry = countries.firstOrNull {
        it.region == selectedRegion
    } ?: countries.firstOrNull { it.region == "BD" }

    var countryDialogOpen by remember { mutableStateOf(false) }
    var countrySearch by remember { mutableStateOf("") }

    val filteredCountries = remember(countrySearch, countries) {
        countries.filter {
            it.name.contains(countrySearch, ignoreCase = true) ||
                it.callingCode.contains(countrySearch)
        }
    }

    // Registration fields
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }

    var birthYear by remember { mutableStateOf("") }
    var birthMonth by remember { mutableStateOf("") }
    var birthDay by remember { mutableStateOf("") }

    var email by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var termsAndPrivacyAccepted by remember {
        mutableStateOf(false)
    }

    var verificationMethod by remember {
        mutableStateOf("email")
    }

    // Login fields
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Main screen state
    var isLogin by remember { mutableStateOf(true) }
    val savedAccounts = remember { NexoSupabase.savedAccounts() }
    var showSavedAccountsDialog by remember { mutableStateOf(false) }
    var registrationStep by remember { mutableStateOf(1) }

    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isSuccessMessage by remember { mutableStateOf(false) }

    fun showMessage(
        text: String,
        success: Boolean = false
    ) {
        message = text
        isSuccessMessage = success
    }

    fun getInternationalPhone(): String? {
        return try {
            val parsed = phoneUtil.parse(
                phoneNumber.trim(),
                selectedRegion
            )

            if (!phoneUtil.isValidNumber(parsed)) {
                null
            } else {
                phoneUtil.format(
                    parsed,
                    PhoneNumberUtil.PhoneNumberFormat.E164
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun validateCurrentStep(): Boolean {
        when (registrationStep) {
            1 -> {
                if (!validPersonName(firstName.trim())) {
                    showMessage(
                        "Enter a valid first name using English letters."
                    )
                    return false
                }

                if (!validPersonName(lastName.trim())) {
                    showMessage(
                        "Enter a valid last name using English letters."
                    )
                    return false
                }

                val dobError = validateDateOfBirth(
                    birthYear,
                    birthMonth,
                    birthDay
                )

                if (dobError != null) {
                    showMessage(dobError)
                    return false
                }
            }

            2 -> {
                if (!validEmail(email)) {
                    showMessage("Enter a valid email address.")
                    return false
                }

                if (getInternationalPhone() == null) {
                    showMessage(
                        "Enter a valid mobile number for the selected country."
                    )
                    return false
                }
            }

            3 -> {
                val pattern = Regex(
                    "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$"
                )

                if (!pattern.matches(password)) {
                    showMessage(
                        "Password must contain at least 8 characters, uppercase and lowercase letters, a number and a special character."
                    )
                    return false
                }

                if (password != confirmPassword) {
                    showMessage("Passwords do not match.")
                    return false
                }
            }
        }

        message = ""
        return true
    }

    suspend fun performAvailabilityCheck(): Boolean {
        val internationalPhone = getInternationalPhone()

        if (internationalPhone == null) {
            showMessage("Please enter a valid mobile number.")
            return false
        }

        isLoading = true
        message = ""

        try {
            val result = checkNexoRegistrationAvailability(
                email = email.trim(),
                mobile = internationalPhone
            )

            if (result.error != null) {
                showMessage(result.error)
                return false
            }

            if (result.emailTaken && result.mobileTaken) {
                showMessage(
                    "This email address and mobile number are already registered. Please log in or use different details."
                )
                return false
            }

            if (result.emailTaken) {
                showMessage(
                    "This email address is already registered. Please log in or use another email address."
                )
                return false
            }

            if (result.mobileTaken) {
                showMessage(
                    "This mobile number is already registered. Please use another mobile number."
                )
                return false
            }

            return true

        } finally {
            isLoading = false
        }
    }

    fun registerAccount() {

        if (!termsAndPrivacyAccepted) {
            showMessage(
                "Please agree to the NEXO Terms & Conditions and acknowledge the Privacy Policy before creating your account."
            )
            return
        }

        if (verificationMethod == "mobile") {
            showMessage(
                "Mobile OTP requires an SMS provider configured in Supabase. Please select email verification."
            )
            return
        }

        val internationalPhone = getInternationalPhone()

        if (internationalPhone == null) {
            showMessage("Please enter a valid mobile number.")
            return
        }

        val signupEmail = email.trim()
        val signupPassword = password
        val signupFirstName = firstName.trim()
        val signupLastName = lastName.trim()

        val signupDob = try {
            "%04d-%02d-%02d".format(
                birthYear.toInt(),
                birthMonth.toInt(),
                birthDay.toInt()
            )
        } catch (_: Exception) {
            showMessage("Please enter a valid date of birth.")
            return
        }

        val signupPhone = internationalPhone

        scope.launch {
            isLoading = true
            message = ""

            try {
                val availability =
                    checkNexoRegistrationAvailability(
                        email = signupEmail,
                        mobile = signupPhone
                    )

                if (availability.error != null) {
                    showMessage(availability.error)
                    return@launch
                }

                if (
                    availability.emailTaken &&
                    availability.mobileTaken
                ) {
                    showMessage(
                        "This email address and mobile number are already registered. Please log in or use different details."
                    )
                    return@launch
                }

                if (availability.emailTaken) {
                    showMessage(
                        "This email address is already registered. Please log in or use another email address."
                    )
                    return@launch
                }

                if (availability.mobileTaken) {
                    showMessage(
                        "This mobile number is already registered. Please use another mobile number."
                    )
                    return@launch
                }

                NexoSupabase.client.auth.signUpWith(
                    Email,
                    redirectUrl = NEXO_REDIRECT_URL
                ) {
                    this.email = signupEmail
                    this.password = signupPassword

                    data = buildJsonObject {
                        put("first_name", signupFirstName)
                        put("last_name", signupLastName)
                        put("date_of_birth", signupDob)
                        put("mobile", signupPhone)
                        put("terms_accepted", true)
                        put("terms_version", "1.0")
                        put("privacy_version", "1.0")
                    }
                }

                showMessage(
                    "Registration submitted. Check your email and confirm your NEXO account before logging in.",
                    true
                )

                isLogin = true
                loginEmail = signupEmail
                loginPassword = ""
                registrationStep = 1
                termsAndPrivacyAccepted = false

            } catch (e: Exception) {
                showMessage(
                    e.message ?: "Registration failed. Please try again."
                )
            } finally {
                isLoading = false
            }
        }
    }

    fun loginAccount() {
        val enteredEmail = loginEmail.trim()
        val enteredPassword = loginPassword

        if (!validEmail(enteredEmail)) {
            showMessage("Enter a valid email address.")
            return
        }

        if (enteredPassword.isBlank()) {
            showMessage("Enter your password.")
            return
        }

        isLoading = true
        message = ""

        scope.launch {
            try {
                NexoSupabase.client.auth.signInWith(Email) {
                    this.email = enteredEmail
                    this.password = enteredPassword
                }

                onAuthenticated()

            } catch (e: Exception) {
                showMessage(
                    e.message ?: "Login failed. Check your email and password."
                )
            } finally {
                isLoading = false
            }
        }
    }

    // New password recovery handler.
    // Email works now; mobile remains available for future OTP implementation.
    fun sendPasswordRecovery() {
        val identifier = recoveryIdentifier.trim()

        if (identifier.isBlank()) {
            showMessage(
                "Enter your registered email address or mobile number."
            )
            return
        }

        if (!validEmail(identifier)) {
            val looksLikeMobile = identifier.matches(
                Regex("^[+0-9()\\s-]{7,}$")
            )

            if (looksLikeMobile) {
                showMessage(
                    "Mobile-number recovery is coming soon. Please use your registered email address for now."
                )
            } else {
                showMessage(
                    "Enter a valid email address or mobile number."
                )
            }
            return
        }

        isLoading = true
        message = ""
        isSuccessMessage = false

        scope.launch {
            try {
                NexoSupabase.client.auth.resetPasswordForEmail(
                    email = identifier,
                    redirectUrl = NEXO_REDIRECT_URL
                )

                showMessage(
                    "If an account exists for this email, a recovery email will be sent. Check your inbox and spam folder.",
                    true
                )

                // Keep the email ready on the login screen.
                loginEmail = identifier

            } catch (e: Exception) {
                showMessage(
                    e.message ?: "Could not request password recovery."
                )
            } finally {
                isLoading = false
            }
        }
    }

    // Legal document screen
    if (legalDocument != null) {

        LegalDocumentScreen(
            title = legalDocument ?: "Terms & Conditions",
            onBack = {
                legalDocument = null
            }
        )

    } else if (showForgotPassword) {

        // Dedicated Forgot Password screen.
        ForgotPasswordScreen(
            identifier = recoveryIdentifier,
            onIdentifierChange = {
                recoveryIdentifier = it
                message = ""
            },
            isLoading = isLoading,
            message = message,
            isSuccessMessage = isSuccessMessage,
            onSendRecovery = {
                sendPasswordRecovery()
            },
            onBackToLogin = {
                if (validEmail(recoveryIdentifier)) {
                    loginEmail = recoveryIdentifier.trim()
                }

                showForgotPassword = false
                message = ""
                isSuccessMessage = false
            }
        )

    } else {

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "NEXO",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Text("Your World. Your People.")

                Spacer(modifier = Modifier.height(28.dp))

                if (isLogin) {

                    Text(
                        "Welcome back",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text("Log in to your NEXO account.")

                    Spacer(modifier = Modifier.height(24.dp))

                    OutlinedTextField(
                        value = loginEmail,
                        onValueChange = { loginEmail = it },
                        label = { Text("Email address") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = loginPassword,
                        onValueChange = { loginPassword = it },
                        label = { Text("Password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation =
                            PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        NexoTextButton(
                            onClick = {
                                recoveryIdentifier = loginEmail
                                message = ""
                                isSuccessMessage = false
                                showForgotPassword = true
                            },
                            enabled = !isLoading
                        ) {
                            Text("Forgot password?")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { loginAccount() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Log In")
                        }
                    }

                    if (savedAccounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showSavedAccountsDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isLoading
                        ) {
                            Text("Use a saved account")
                        }
                    }

                    if (showSavedAccountsDialog) {
                        AlertDialog(
                            onDismissRequest = { showSavedAccountsDialog = false },
                            title = { Text("Saved NEXO accounts") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    savedAccounts.forEach { account ->
                                        OutlinedButton(
                                            onClick = {
                                                showSavedAccountsDialog = false
                                                onSwitchSavedAccount(account.slotId)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Text(account.displayName, fontWeight = FontWeight.SemiBold)
                                                Text(account.email, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                NexoTextButton(onClick = { showSavedAccountsDialog = false }) {
                                    Text("Cancel")
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    NexoTextButton(
                        onClick = {
                            isLogin = false
                            registrationStep = 1
                            termsAndPrivacyAccepted = false
                            message = ""
                        },
                        enabled = !isLoading
                    ) {
                        Text("Create a new NEXO account")
                    }

                } else {

                    Text(
                        "Create your account",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Registration • Step $registrationStep of 4",
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf(
                            "Personal",
                            "Contact",
                            "Security",
                            "Verify"
                        ).forEachIndexed { index, title ->
                            Text(
                                text = if (registrationStep == index + 1) {
                                    "● $title"
                                } else {
                                    title
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (registrationStep == index + 1) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    when (registrationStep) {

                        1 -> {
                            Text(
                                "Personal Information",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = firstName,
                                onValueChange = { firstName = it },
                                label = { Text("First name *") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = lastName,
                                onValueChange = { lastName = it },
                                label = { Text("Last name *") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Text(
                                "Date of birth",
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "Your date of birth will remain private by default.",
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = birthYear,
                                    onValueChange = {
                                        birthYear = it
                                            .filter(Char::isDigit)
                                            .take(4)
                                    },
                                    label = { Text("Year") },
                                    placeholder = { Text("2000") },
                                    modifier = Modifier.weight(1.4f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    )
                                )

                                OutlinedTextField(
                                    value = birthMonth,
                                    onValueChange = {
                                        birthMonth = it
                                            .filter(Char::isDigit)
                                            .take(2)
                                    },
                                    label = { Text("Month") },
                                    placeholder = { Text("01") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    )
                                )

                                OutlinedTextField(
                                    value = birthDay,
                                    onValueChange = {
                                        birthDay = it
                                            .filter(Char::isDigit)
                                            .take(2)
                                    },
                                    label = { Text("Day") },
                                    placeholder = { Text("01") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                "You must be at least 13 years old to register. Additional parental consent may be required by applicable law.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        2 -> {
                            Text(
                                "Contact Information",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email address *") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email
                                )
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            Text(
                                "Mobile number",
                                fontWeight = FontWeight.SemiBold
                            )

                            Text(
                                "The initial country is detected from your mobile network when available. You can also select another country.",
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedButton(
                                onClick = {
                                    countrySearch = ""
                                    countryDialogOpen = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "${selectedCountry?.name ?: "Select country"} " +
                                        "(${selectedCountry?.callingCode ?: ""})"
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = phoneNumber,
                                onValueChange = {
                                    phoneNumber = it.filter { character ->
                                        character.isDigit() ||
                                            character == '+' ||
                                            character == ' ' ||
                                            character == '-' ||
                                            character == '(' ||
                                            character == ')'
                                    }
                                },
                                label = { Text("Mobile number *") },
                                leadingIcon = {
                                    Text(
                                        selectedCountry?.callingCode ?: "",
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone
                                )
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                "Enter your number without the country code. NEXO will add the selected calling code.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        3 -> {
                            Text(
                                "Account Security",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Password *") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation =
                                    PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = { Text("Confirm password *") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation =
                                    PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password
                                )
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                "Password requirements:",
                                fontWeight = FontWeight.SemiBold
                            )

                            Text("• At least 8 characters")
                            Text("• At least one uppercase letter")
                            Text("• At least one lowercase letter")
                            Text("• At least one number")
                            Text("• At least one special character")
                        }

                        4 -> {
                            Text(
                                "Verification Method",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        verificationMethod = "email"
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = verificationMethod == "email",
                                    onClick = {
                                        verificationMethod = "email"
                                    }
                                )

                                Column {
                                    Text(
                                        "Email verification",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        email,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        verificationMethod = "mobile"
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = verificationMethod == "mobile",
                                    onClick = {
                                        verificationMethod = "mobile"
                                    }
                                )

                                Column {
                                    Text(
                                        "Mobile OTP verification",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "SMS provider setup required",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            if (verificationMethod == "mobile") {
                                Text(
                                    "Mobile OTP is not available until an SMS provider is configured in Supabase. Select email verification to register now.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                            Divider()
                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                "Review your information",
                                fontWeight = FontWeight.Bold
                            )

                            Text("Name: $firstName $lastName")
                            Text(
                                "Date of birth: $birthYear-$birthMonth-$birthDay"
                            )
                            Text("Email: $email")
                            Text(
                                "Mobile: ${
                                    getInternationalPhone() ?: "Invalid number"
                                }"
                            )

                            Spacer(modifier = Modifier.height(20.dp))
                            Divider()
                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                "Terms & Conditions and Privacy Policy",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Checkbox(
                                    checked = termsAndPrivacyAccepted,
                                    onCheckedChange = {
                                        termsAndPrivacyAccepted = it
                                        message = ""
                                    }
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 12.dp)
                                ) {
                                    Text(
                                        "I agree to the NEXO Terms & Conditions and confirm that I have read and understood the Privacy Policy.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = "View Terms & Conditions",
                                        color = MaterialTheme.colorScheme.primary,
                                        textDecoration = TextDecoration.Underline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.clickable {
                                            legalDocument = "Terms & Conditions"
                                        }
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "View Privacy Policy",
                                        color = MaterialTheme.colorScheme.primary,
                                        textDecoration = TextDecoration.Underline,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.clickable {
                                            legalDocument = "Privacy Policy"
                                        }
                                    )
                                }
                            }

                            if (!termsAndPrivacyAccepted) {
                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    "This checkbox is mandatory to create your NEXO account.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (registrationStep > 1) {
                            OutlinedButton(
                                onClick = {
                                    registrationStep--
                                    message = ""
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !isLoading
                            ) {
                                Text("Back")
                            }
                        }

                        Button(
                            onClick = {
                                when {
                                    registrationStep == 2 -> {
                                        if (validateCurrentStep()) {
                                            scope.launch {
                                                val available =
                                                    performAvailabilityCheck()

                                                if (available) {
                                                    registrationStep = 3
                                                    message = ""
                                                }
                                            }
                                        }
                                    }

                                    registrationStep < 4 -> {
                                        if (validateCurrentStep()) {
                                            registrationStep++
                                            message = ""
                                        }
                                    }

                                    else -> {
                                        registerAccount()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !isLoading
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.height(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    if (registrationStep == 4) {
                                        "Create Account"
                                    } else if (registrationStep == 2) {
                                        "Check & Continue"
                                    } else {
                                        "Continue"
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    NexoTextButton(
                        onClick = {
                            isLogin = true
                            registrationStep = 1
                            termsAndPrivacyAccepted = false
                            message = ""
                        },
                        enabled = !isLoading
                    ) {
                        Text("Already have an account? Log in")
                    }
                }

                if (message.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = message,
                        color = if (isSuccessMessage) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    // Searchable country dialog.
    if (countryDialogOpen && legalDocument == null && !showForgotPassword) {
        Dialog(
            onDismissRequest = {
                countryDialogOpen = false
            }
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        "Select your country",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = countrySearch,
                        onValueChange = { countrySearch = it },
                        label = {
                            Text("Search country or calling code")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "${filteredCountries.size} countries and territories",
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp)
                    ) {
                        items(
                            items = filteredCountries,
                            key = { it.region }
                        ) { country ->

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedRegion = country.region
                                        countryDialogOpen = false
                                        countrySearch = ""
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        country.name,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        country.region,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Text(
                                    country.callingCode,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Divider()
                        }

                        if (filteredCountries.isEmpty()) {
                            item {
                                Text(
                                    "No matching country found.",
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    NexoTextButton(
                        onClick = {
                            countryDialogOpen = false
                            countrySearch = ""
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

// Dedicated Forgot Password screen.
@Composable
private fun ForgotPasswordScreen(
    identifier: String,
    onIdentifierChange: (String) -> Unit,
    isLoading: Boolean,
    message: String,
    isSuccessMessage: Boolean,
    onSendRecovery: () -> Unit,
    onBackToLogin: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text = "NEXO",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text("Your World. Your People.")

            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text = "Forgot Password?",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Enter the email address or mobile number registered with your NEXO account.",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(28.dp))

            OutlinedTextField(
                value = identifier,
                onValueChange = onIdentifierChange,
                label = {
                    Text("Registered email or mobile number")
                },
                placeholder = {
                    Text("Email address or mobile number")
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Email recovery is available now. Mobile-number recovery will be added soon.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onSendRecovery,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Send Recovery Link")
                }
            }

            if (message.isNotBlank()) {
                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = message,
                    color = if (isSuccessMessage) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            NexoTextButton(
                onClick = onBackToLogin,
                enabled = !isLoading
            ) {
                Text("Back to Log In")
            }
        }
    }
}
