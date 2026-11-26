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
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber
import java.time.LocalDate
import java.util.Locale

private const val NEXO_REDIRECT_URL =
    "com.nexo.community://login-callback"

private data class NexoCountry(
    val region: String,
    val name: String,
    val callingCode: String
)

/**
 * Detects the country of the current mobile network.
 * Fallback order:
 * 1. Mobile network country
 * 2. SIM country
 * 3. Android device locale
 * 4. Bangladesh
 */
private fun detectPhoneCountry(context: Context): String {
    val supportedCountries = Locale.getISOCountries().toSet()

    val telephonyManager = runCatching {
        context.getSystemService(Context.TELEPHONY_SERVICE)
                as? TelephonyManager
    }.getOrNull()

    val networkCountry = runCatching {
        telephonyManager?.networkCountryIso
            ?.uppercase(Locale.ROOT)
    }.getOrNull()

    val simCountry = runCatching {
        telephonyManager?.simCountryIso
            ?.uppercase(Locale.ROOT)
    }.getOrNull()

    val deviceCountry = Locale.getDefault()
        .country
        .uppercase(Locale.ROOT)

    return listOf(
        networkCountry,
        simCountry,
        deviceCountry,
        "BD"
    ).firstOrNull {
        !it.isNullOrBlank() && it in supportedCountries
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
        if (year.length != 4 ||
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

        val age = java.time.Period.between(dob, today).years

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
fun AuthScreen(onAuthenticated: () -> Unit) {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phoneUtil = remember { PhoneNumberUtil.getInstance() }

    // All ISO-listed countries and territories, with calling codes.
    val countries = remember {
        Locale.getISOCountries()
            .mapNotNull { region ->
                val countryName = Locale("", region)
                    .getDisplayCountry(Locale.ENGLISH)

                val callingCode =
                    phoneUtil.getCountryCodeForRegion(region)

                if (countryName.isBlank() || callingCode <= 0) {
                    null
                } else {
                    NexoCountry(
                        region = region,
                        name = countryName,
                        callingCode = "+$callingCode"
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

    var termsAccepted by remember { mutableStateOf(false) }
    var privacyAccepted by remember { mutableStateOf(false) }

    var verificationMethod by remember {
        mutableStateOf("email")
    }

    // Login fields
    var loginEmail by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }

    // Screen state
    var isLogin by remember { mutableStateOf(true) }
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

    fun validatePhone(): String? {
        return try {
            val parsedNumber = phoneUtil.parse(
                phoneNumber.trim(),
                selectedRegion
            )

            if (!phoneUtil.isValidNumber(parsedNumber)) {
                "Enter a valid mobile number for the selected country."
            } else {
                null
            }
        } catch (_: Exception) {
            "Enter a valid mobile number."
        }
    }

    fun getInternationalPhone(): String? {
        return try {
            val parsedNumber = phoneUtil.parse(
                phoneNumber.trim(),
                selectedRegion
            )

            if (!phoneUtil.isValidNumber(parsedNumber)) {
                null
            } else {
                phoneUtil.format(
                    parsedNumber,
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

                val phoneError = validatePhone()

                if (phoneError != null) {
                    showMessage(phoneError)
                    return false
                }
            }

            3 -> {
                val passwordPattern =
                    Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$")

                if (!passwordPattern.matches(password)) {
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

    fun registerAccount() {
        if (!termsAccepted || !privacyAccepted) {
            showMessage(
                "You must accept the Terms and Conditions and Privacy Policy."
            )
            return
        }

        if (verificationMethod == "mobile") {
            showMessage(
                "Mobile OTP registration is not available yet. SMS provider configuration is required. Please select email verification."
            )
            return
        }

        val internationalPhone = getInternationalPhone()

        if (internationalPhone == null) {
            showMessage("Please enter a valid mobile number.")
            return
        }

        isLoading = true
        message = ""

        scope.launch {
            try {
                NexoSupabase.client.auth.signUpWith(
                    Email,
                    redirectUrl = NEXO_REDIRECT_URL
                ) {
                    this.email = email.trim()
                    this.password = password

                    data = buildJsonObject {
                        put("first_name", firstName.trim())
                        put("last_name", lastName.trim())
                        put(
                            "date_of_birth",
                            "%04d-%02d-%02d".format(
                                birthYear.toInt(),
                                birthMonth.toInt(),
                                birthDay.toInt()
                            )
                        )
                        put("mobile", internationalPhone)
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
                loginEmail = email.trim()
                loginPassword = ""
                registrationStep = 1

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
        if (!validEmail(loginEmail)) {
            showMessage("Enter a valid email address.")
            return
        }

        if (loginPassword.isBlank()) {
            showMessage("Enter your password.")
            return
        }

        isLoading = true
        message = ""

        scope.launch {
            try {
                NexoSupabase.client.auth.signInWith(Email) {
                    email = loginEmail.trim()
                    password = loginPassword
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

    fun sendPasswordRecovery() {
        if (!validEmail(loginEmail)) {
            showMessage(
                "Enter your registered email address first."
            )
            return
        }

        isLoading = true
        message = ""

        scope.launch {
            try {
                NexoSupabase.client.auth.resetPasswordForEmail(
                    email = loginEmail.trim(),
                    redirectUrl = NEXO_REDIRECT_URL
                )

                showMessage(
                    "If an account exists for this email, a password recovery email will be sent.",
                    true
                )

            } catch (e: Exception) {
                showMessage(
                    e.message ?: "Could not request password recovery."
                )
            } finally {
                isLoading = false
            }
        }
    }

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

            Text(
                text = "Your World. Your People.",
                style = MaterialTheme.typography.bodyLarge
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (isLogin) {

                Text(
                    text = "Welcome back",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Log in to your NEXO account."
                )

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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { sendPasswordRecovery() },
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

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    onClick = {
                        isLogin = false
                        registrationStep = 1
                        message = ""
                    }
                ) {
                    Text("Create a new NEXO account")
                }

            } else {

                Text(
                    text = "Create your account",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "Registration • Step $registrationStep of 4",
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

                    // STEP 1: PERSONAL INFORMATION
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = birthYear,
                                onValueChange = {
                                    birthYear = it.filter(Char::isDigit)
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
                                    birthMonth = it.filter(Char::isDigit)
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
                                    birthDay = it.filter(Char::isDigit)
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
                            "You must be at least 13 years old to create an account. Additional parental consent may be required by applicable law.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    // STEP 2: CONTACT INFORMATION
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
                            "Choose your country. The initial selection is detected from your mobile network when available.",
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

                    // STEP 3: PASSWORD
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

                    // STEP 4: VERIFICATION AND REVIEW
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
                            "Mobile: ${getInternationalPhone() ?: "Invalid number"}"
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = termsAccepted,
                                onCheckedChange = {
                                    termsAccepted = it
                                }
                            )

                            Text(
                                "I accept the NEXO Terms and Conditions."
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = privacyAccepted,
                                onCheckedChange = {
                                    privacyAccepted = it
                                }
                            )

                            Text(
                                "I have read and accept the Privacy Policy."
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
                            if (registrationStep < 4) {
                                if (validateCurrentStep()) {
                                    registrationStep++
                                }
                            } else {
                                registerAccount()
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
                                } else {
                                    "Continue"
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    onClick = {
                        isLogin = true
                        registrationStep = 1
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

    // SEARCHABLE COUNTRY SELECTION DIALOG
    if (countryDialogOpen) {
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
                        onValueChange = {
                            countrySearch = it
                        },
                        label = { Text("Search country or calling code") },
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

                    TextButton(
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
