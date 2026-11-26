
package com.nexo.community

import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import com.google.i18n.phonenumbers.PhoneNumberUtil
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.Period
import java.util.Locale

private val RegistrationBlue = Color(0xFF356AE6)
private val RegistrationPurple = Color(0xFF7652D6)

private data class NexoCountry(
    val region: String,
    val name: String,
    val callingCode: String
)

@Composable
fun AuthScreen(onAuthenticated: () -> Unit) {

    var isSignUp by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }

    // Personal information
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var birthYear by remember { mutableStateOf("") }
    var birthMonth by remember { mutableStateOf("") }
    var birthDay by remember { mutableStateOf("") }

    // Contact information
    var email by remember { mutableStateOf("") }
    var selectedRegion by remember { mutableStateOf("") }
    var phoneNumber by remember { mutableStateOf("") }

    // Country dropdown
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var countrySearch by remember { mutableStateOf("") }

    // Password and verification
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var verificationMethod by remember { mutableStateOf("email") }
    var termsAccepted by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var successMessage by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val phoneUtil = remember { PhoneNumberUtil.getInstance() }

    // Load all regions supported by Google's phone-number library.
    val countries = remember {
        phoneUtil.supportedRegions
            .mapNotNull { region ->
                val name = Locale("", region).getDisplayCountry(Locale.ENGLISH)
                val callingCode = phoneUtil.getCountryCodeForRegion(region)

                if (name.isBlank() || callingCode <= 0) {
                    null
                } else {
                    NexoCountry(
                        region = region,
                        name = name,
                        callingCode = "+$callingCode"
                    )
                }
            }
            .distinctBy { it.region }
            .sortedBy { it.name }
    }

    val selectedCountry = countries.firstOrNull {
        it.region == selectedRegion
    }

    val filteredCountries = countries.filter {
        it.name.contains(countrySearch, ignoreCase = true) ||
            it.callingCode.contains(countrySearch)
    }

    val dateOfBirth = remember(birthYear, birthMonth, birthDay) {
        if (
            birthYear.length == 4 &&
            birthMonth.length in 1..2 &&
            birthDay.length in 1..2
        ) {
            runCatching {
                LocalDate.of(
                    birthYear.toInt(),
                    birthMonth.toInt(),
                    birthDay.toInt()
                ).toString()
            }.getOrDefault("")
        } else {
            ""
        }
    }

    fun validName(value: String): Boolean {
        return value.trim().matches(
            Regex("^[A-Za-z][A-Za-z '-]*$")
        )
    }

    fun validEmail(value: String): Boolean {
        return Patterns.EMAIL_ADDRESS
            .matcher(value.trim())
            .matches()
    }

    fun getInternationalPhoneNumber(): String? {
        if (selectedRegion.isBlank() || phoneNumber.isBlank()) {
            return null
        }

        return try {
            val parsed = phoneUtil.parse(
                phoneNumber.trim(),
                selectedRegion
            )

            if (!phoneUtil.isValidNumberForRegion(
                    parsed,
                    selectedRegion
                )
            ) {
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

    fun validPassword(value: String): Boolean {
        return value.length >= 8 &&
            value.any { it.isUpperCase() } &&
            value.any { it.isLowerCase() } &&
            value.any { it.isDigit() } &&
            value.any { !it.isLetterOrDigit() }
    }

    fun validDateOfBirth(): Boolean {
        return try {
            val dob = LocalDate.parse(dateOfBirth)
            val today = LocalDate.now()
            val age = Period.between(dob, today).years

            !dob.isAfter(today) && age >= 13 && age <= 120
        } catch (_: Exception) {
            false
        }
    }

    fun validateStep(): Boolean {
        message = ""

        when (step) {
            0 -> {
                if (!validName(firstName)) {
                    message = "Enter a valid first name using English letters."
                    return false
                }

                if (!validName(lastName)) {
                    message = "Enter a valid last name using English letters."
                    return false
                }

                if (
                    birthYear.length != 4 ||
                    birthMonth.isBlank() ||
                    birthDay.isBlank() ||
                    !validDateOfBirth()
                ) {
                    message = "Enter a valid date of birth. You must be at least 13 years old."
                    return false
                }
            }

            1 -> {
                if (!validEmail(email)) {
                    message = "Enter a valid email address."
                    return false
                }

                if (selectedRegion.isBlank()) {
                    message = "Please select your country."
                    return false
                }

                if (getInternationalPhoneNumber() == null) {
                    message = "Enter a valid mobile number for your selected country."
                    return false
                }
            }

            2 -> {
                if (!validPassword(password)) {
                    message = "Password must contain at least 8 characters, uppercase and lowercase letters, a number and a special character."
                    return false
                }

                if (password != confirmPassword) {
                    message = "Passwords do not match."
                    return false
                }
            }
        }

        return true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(
            modifier = Modifier
                .size(76.dp)
                .background(
                    Brush.linearGradient(
                        listOf(RegistrationBlue, RegistrationPurple)
                    ),
                    RoundedCornerShape(22.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "∞",
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "NEXO",
            fontSize = 30.sp,
            fontWeight = FontWeight.ExtraBold
        )

        Text(
            "Your World. Your People.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(28.dp))

        if (isSignUp) {

            Text(
                "Create your NEXO account",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "Step ${step + 1} of 4",
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = (step + 1) / 4f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp),
                color = RegistrationBlue
            )

            Spacer(Modifier.height(12.dp))

            Text(
                listOf(
                    "Personal Information",
                    "Contact Information",
                    "Password & Security",
                    "Verification & Review"
                )[step],
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(20.dp))

            when (step) {

                // STEP 1: PERSONAL INFORMATION
                0 -> {

                    OutlinedTextField(
                        value = firstName,
                        onValueChange = {
                            firstName = it
                            message = ""
                        },
                        label = { Text("First name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = lastName,
                        onValueChange = {
                            lastName = it
                            message = ""
                        },
                        label = { Text("Last name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(18.dp))

                    Text(
                        "Date of birth *",
                        modifier = Modifier.fillMaxWidth(),
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                        OutlinedTextField(
                            value = birthYear,
                            onValueChange = {
                                birthYear = it.filter(Char::isDigit).take(4)
                                message = ""
                            },
                            label = { Text("YYYY") },
                            placeholder = { Text("1993") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )

                        OutlinedTextField(
                            value = birthMonth,
                            onValueChange = {
                                birthMonth = it.filter(Char::isDigit).take(2)
                                message = ""
                            },
                            label = { Text("MM") },
                            placeholder = { Text("08") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = birthDay,
                            onValueChange = {
                                birthDay = it.filter(Char::isDigit).take(2)
                                message = ""
                            },
                            label = { Text("DD") },
                            placeholder = { Text("30") },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number
                            ),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        "Example: 1993 / 08 / 30. Your date of birth will remain private.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // STEP 2: CONTACT INFORMATION
                1 -> {

                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            message = ""
                        },
                        label = { Text("Email address *") },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "Select your country *",
                        modifier = Modifier.fillMaxWidth(),
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(Modifier.height(8.dp))

                    // Searchable country dropdown
                    Box(modifier = Modifier.fillMaxWidth()) {

                        OutlinedTextField(
                            value = if (selectedCountry == null) {
                                ""
                            } else {
                                "${selectedCountry.name} (${selectedCountry.callingCode})"
                            },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Country / Calling code") },
                            placeholder = { Text("Choose your country") },
                            trailingIcon = {
                                Text(
                                    if (countryMenuExpanded) "▲" else "▼",
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    countryMenuExpanded = true
                                }
                        )

                        DropdownMenu(
                            expanded = countryMenuExpanded,
                            onDismissRequest = {
                                countryMenuExpanded = false
                                countrySearch = ""
                            },
                            modifier = Modifier
                                .heightIn(max = 360.dp)
                                .widthIn(min = 280.dp, max = 340.dp)
                        ) {

                            OutlinedTextField(
                                value = countrySearch,
                                onValueChange = {
                                    countrySearch = it
                                },
                                label = { Text("Search country") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .heightIn(max = 280.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                filteredCountries.forEach { country ->

                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "${country.name} (${country.callingCode})",
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            selectedRegion = country.region
                                            phoneNumber = ""
                                            countryMenuExpanded = false
                                            countrySearch = ""
                                            message = ""
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = {
                            phoneNumber = it.filter {
                                it.isDigit() || it == '+' ||
                                    it == ' ' || it == '-' ||
                                    it == '(' || it == ')'
                            }
                            message = ""
                        },
                        label = { Text("Mobile number *") },
                        placeholder = { Text("Enter number without country code") },
                        leadingIcon = {
                            Text(
                                selectedCountry?.callingCode ?: "+",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Choose your country first. Enter the remaining mobile number without the country calling code.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // STEP 3: PASSWORD
                2 -> {

                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            message = ""
                        },
                        label = { Text("Password *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            message = ""
                        },
                        label = { Text("Confirm password *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "Password requirements:",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )

                    Text(
                        "• At least 8 characters\n• One uppercase letter\n• One lowercase letter\n• One number\n• One special character",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // STEP 4: VERIFICATION AND REVIEW
                3 -> {

                    Text(
                        "Choose your verification method",
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = verificationMethod == "email",
                            onClick = {
                                verificationMethod = "email"
                                message = ""
                            }
                        )

                        Column {
                            Text("Email verification")
                            Text(
                                email,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = verificationMethod == "mobile",
                            onClick = {
                                verificationMethod = "mobile"
                                message = ""
                            }
                        )

                        Column {
                            Text("Mobile OTP verification")
                            Text(
                                "Requires SMS provider configuration",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(
                        Modifier.padding(vertical = 14.dp)
                    )

                    Text(
                        "Review your information",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    ReviewRow("First name", firstName)
                    ReviewRow("Last name", lastName)
                    ReviewRow("Date of birth", dateOfBirth)

                    ReviewRow("Email", email)

                    ReviewRow(
                        "Country",
                        selectedCountry?.name ?: ""
                    )

                    ReviewRow(
                        "Mobile",
                        getInternationalPhoneNumber() ?: ""
                    )

                    ReviewRow(
                        "Verification",
                        if (verificationMethod == "email") {
                            "Email"
                        } else {
                            "Mobile OTP"
                        }
                    )

                    Spacer(Modifier.height(16.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {

                        Checkbox(
                            checked = termsAccepted,
                            onCheckedChange = {
                                termsAccepted = it
                                message = ""
                            }
                        )

                        Text(
                            "I confirm that my date of birth is accurate and I accept the NEXO Terms of Service and Privacy Policy.",
                            fontSize = 12.sp
                        )
                    }

                    Text(
                        "Your email, mobile number and date of birth will not be publicly displayed.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            if (step > 0) {
                OutlinedButton(
                    onClick = {
                        step--
                        message = ""
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back")
                }

                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {

                    if (!validateStep()) {
                        return@Button
                    }

                    if (step < 3) {
                        step++
                        message = ""
                    } else {

                        if (!termsAccepted) {
                            message = "Please accept the Terms of Service and Privacy Policy."
                            return@Button
                        }

                        if (verificationMethod == "mobile") {
                            message = "Mobile OTP registration is not available yet. An SMS provider must be configured first. Please select Email verification for now."
                            return@Button
                        }

                        val internationalNumber =
                            getInternationalPhoneNumber()

                        if (internationalNumber == null) {
                            message = "Please check your selected country and mobile number."
                            return@Button
                        }

                        scope.launch {
                            loading = true
                            message = ""
                            successMessage = false

                            try {

                                NexoSupabase.client.auth.signUpWith(
                                    Email,
                                    redirectUrl = "com.nexo.community://login-callback"
                                ) {

                                    this.email = email.trim()
                                    this.password = password

                                    data = buildJsonObject {
                                        put("first_name", firstName.trim())
                                        put("last_name", lastName.trim())
                                        put("date_of_birth", dateOfBirth)
                                        put("mobile", internationalNumber)
                                        put("terms_accepted", true)
                                        put("terms_version", "1.0")
                                        put("privacy_version", "1.0")
                                    }
                                }

                                successMessage = true
                                message =
                                    "Registration submitted! Check ${email.trim()} for your verification email. Open the confirmation link to activate your NEXO account. Check Spam or Junk if necessary."

                            } catch (e: Exception) {

                                val errorText = e.message.orEmpty()

                                message = when {
                                    errorText.contains(
                                        "already registered",
                                        ignoreCase = true
                                    ) ||
                                    errorText.contains(
                                        "already exists",
                                        ignoreCase = true
                                    ) -> {
                                        "This email may already be registered. Please sign in or use password recovery."
                                    }

                                    errorText.contains(
                                        "rate limit",
                                        ignoreCase = true
                                    ) -> {
                                        "Email sending limit reached. Please wait before requesting another verification email."
                                    }

                                    errorText.contains(
                                        "mobile",
                                        ignoreCase = true
                                    ) ||
                                    errorText.contains(
                                        "duplicate key",
                                        ignoreCase = true
                                    ) -> {
                                        "This mobile number may already be registered. Please check your number or contact support."
                                    }

                                    else -> {
                                        errorText.ifBlank {
                                            "Registration failed. Please try again."
                                        }
                                    }
                                }

                                successMessage = false

                            } finally {
                                loading = false
                            }
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {

                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(
                        if (step == 3) "Create NEXO Account"
                        else "Continue"
                    )
                }
            }

        } else {

            // EXISTING SIGN-IN SCREEN

            Text(
                "Welcome back",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    message = ""
                },
                label = { Text("Email address") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    message = ""
                },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    message = ""

                    if (email.isBlank() || password.isBlank()) {
                        message = "Please enter your email and password."
                        return@Button
                    }

                    scope.launch {
                        loading = true

                        try {
                            NexoSupabase.client.auth.signInWith(Email) {
                                this.email = email.trim()
                                this.password = password
                            }

                            onAuthenticated()

                        } catch (e: Exception) {

                            val errorText = e.message.orEmpty()

                            message = when {
                                errorText.contains(
                                    "email not confirmed",
                                    ignoreCase = true
                                ) ||
                                errorText.contains(
                                    "email_not_confirmed",
                                    ignoreCase = true
                                ) -> {
                                    "Please verify your email before signing in."
                                }

                                errorText.contains(
                                    "invalid login credentials",
                                    ignoreCase = true
                                ) -> {
                                    "Incorrect email or password."
                                }

                                else -> {
                                    errorText.ifBlank {
                                        "Sign in failed. Please try again."
                                    }
                                }
                            }

                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {

                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Sign In")
                }
            }

            TextButton(
                onClick = {
                    if (email.isBlank()) {
                        message = "Enter your email address first."
                    } else {
                        scope.launch {
                            loading = true

                            try {
                                NexoSupabase.client.auth.resetPasswordForEmail(
                                    email.trim()
                                )

                                successMessage = true
                                message =
                                    "Password recovery email requested. Check your inbox."

                            } catch (e: Exception) {
                                successMessage = false
                                message = e.message
                                    ?: "Could not request password recovery."

                            } finally {
                                loading = false
                            }
                        }
                    }
                },
                enabled = !loading
            ) {
                Text("Forgot password?")
            }
        }

        Spacer(Modifier.height(12.dp))

        TextButton(
            onClick = {
                isSignUp = !isSignUp
                step = 0
                message = ""
                successMessage = false
            },
            enabled = !loading
        ) {
            Text(
                if (isSignUp)
                    "Already have an account? Sign in"
                else
                    "New to NEXO? Create an account"
            )
        }

        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))

            Text(
                text = message,
                color = if (successMessage) {
                    Color(0xFF16834A)
                } else {
                    MaterialTheme.colorScheme.error
                },
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun ReviewRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
