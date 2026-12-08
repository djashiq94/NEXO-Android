package com.nexo.community

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val EFFECTIVE_DATE = "To be announced"
private const val LAST_UPDATED = "To be announced"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalDocumentScreen(
    title: String,
    onBack: () -> Unit
) {
    val isTerms = title == "Terms & Conditions"
    val document = if (isTerms) termsText else privacyText

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = NexoSpacing.lg, vertical = NexoSpacing.md)
        ) {
            Text(
                text = "NEXO",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Your World. Your People.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(NexoSpacing.md))

            Text(
                "Effective Date: $EFFECTIVE_DATE",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "Last Updated: $LAST_UPDATED",
                style = MaterialTheme.typography.bodySmall
            )

            NexoDivider(
                modifier = Modifier.padding(vertical = 18.dp)
            )

            Text(
                text = document,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = MaterialTheme.typography.bodyMedium.lineHeight * 1.35
            )

            Spacer(Modifier.height(30.dp))

            Text(
                "NEXO – Your World. Your People.",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(NexoSpacing.lg))
        }
    }
}

private val termsText = """
NEXO – TERMS & CONDITIONS

1. ABOUT NEXO

NEXO is a social and community platform designed to help people connect, communicate, share content, participate in communities and stay connected with friends and family.

Depending on availability and implementation, NEXO may provide:

• User profiles and profile/cover photos.
• Friend requests, connections and followers.
• Text, photo and video posts.
• Reactions, comments and content sharing.
• Public, private and secret groups.
• Direct messaging.
• Photo albums and memories.
• Events, invitations and RSVP features.
• Notifications and activity updates.
• Privacy and account settings.
• Community administration and moderation tools.

Some features may be introduced, changed, suspended or discontinued over time.

2. ELIGIBILITY AND AGE REQUIREMENTS

You may use NEXO only if you are legally permitted to do so under applicable laws.

You must provide accurate information about your age when registering.

NEXO is not intended to be used by children without the consent required by applicable law.

Where applicable law requires parental or legal guardian consent for users under 18, that consent must be obtained and verified before the relevant personal data is processed.

Until NEXO provides an appropriate parental or guardian consent process, registration may be restricted to individuals aged 18 or older.

You must not misrepresent your age or use another person's information to create an account.

3. ACCOUNT REGISTRATION

To create a NEXO account, you may be required to provide:

• First name and last name.
• Date of birth.
• Email address.
• Mobile phone number.
• Password.
• Other information requested during registration.

You agree that:

• Your registration information will be accurate and up to date.
• You will use an email address and mobile number that you are authorised to use.
• You will not impersonate another person.
• You will not create accounts using false or misleading information.
• You will keep your login credentials secure.
• You will notify NEXO if you suspect unauthorised access.

Email verification may be required before account access is permitted.

NEXO may reject, restrict or suspend registration where information is inaccurate, incomplete, fraudulent or otherwise violates these Terms.

4. ACCOUNT SECURITY

You are responsible for activities carried out through your account, subject to applicable law.

You must:

• Keep your password confidential.
• Avoid sharing login credentials.
• Use a secure device and connection where reasonably possible.
• Notify NEXO of suspected account compromise.
• Avoid attempting to access another user's account.

NEXO may take reasonable measures to protect accounts and investigate suspicious activity.

5. USER CONTENT

"User Content" means any material you submit, upload, publish, transmit or share through NEXO.

This may include profile information, photographs, posts, comments, reactions, messages, group content, event information and other material.

You retain ownership of content that you create, subject to the rights of other people and applicable laws.

By submitting User Content, you grant NEXO a non-exclusive, worldwide, royalty-free licence to host, store, reproduce, display, transmit and distribute that content only as reasonably necessary to operate, maintain, secure and provide the Service.

This licence ends when the content is deleted or your account is closed, except where continued retention is necessary for legal compliance, security, dispute resolution, backups or other lawful purposes.

You confirm that:

• You own the content or have permission to share it.
• Your content does not violate another person's rights.
• Your content does not violate applicable law.
• You have permission to share images, recordings or personal information involving other people.

6. ACCEPTABLE USE

You agree to use NEXO responsibly and lawfully.

You must not:

• Harass, threaten, bully or intimidate other users.
• Publish content intended to humiliate or unlawfully harm another person.
• Share another person's private information without appropriate permission.
• Impersonate another person or organisation.
• Use NEXO to commit fraud or deception.
• Publish unlawful, defamatory or deliberately misleading material.
• Upload malicious software, harmful files or security threats.
• Attempt to gain unauthorised access to NEXO or its systems.
• Interfere with the normal operation of the Service.
• Use automated systems to collect user information without authorisation.
• Spam users or distribute unsolicited commercial messages.
• Violate intellectual property, privacy or other legal rights.
• Use NEXO for any unlawful purpose.

NEXO may investigate suspected violations and take appropriate action.

7. FRIENDS, FOLLOWERS AND CONNECTIONS

NEXO may allow users to send friend requests, follow other users or establish connections.

You are responsible for choosing whom to connect with.

Other users may be able to see certain profile information, posts or activity depending on your privacy settings and the features available.

You should review your privacy settings regularly.

NEXO does not guarantee the identity, accuracy or trustworthiness of information provided by other users.

8. POSTS, COMMENTS AND INTERACTIONS

NEXO may allow users to publish posts, comment, react, share content and interact with other users.

You are responsible for your interactions and the content you publish.

NEXO may remove or restrict content that violates these Terms, applicable law or community standards.

Content shared by another user does not necessarily represent the views of NEXO.

9. GROUPS AND COMMUNITIES

NEXO may support public, private and secret groups.

Group administrators may manage membership, content and participation within their groups, subject to NEXO's policies and applicable law.

Group administrators must not use their privileges to harass users, misuse personal information or violate these Terms.

NEXO may intervene where necessary to address abuse, security risks or legal concerns.

10. DIRECT MESSAGING

Where messaging features are available, users may communicate directly with other users.

You agree not to use messaging to harass or threaten others, send spam or fraudulent messages, distribute unlawful content, share private information without permission or attempt to deceive or exploit other users.

Do not assume that messages are confidential or protected by end-to-end encryption unless NEXO expressly confirms that such protection is implemented.

11. EVENTS AND INVITATIONS

NEXO may allow users to create events, send invitations and respond to event invitations.

Event creators are responsible for providing accurate event information.

NEXO does not guarantee the accuracy, safety or successful organisation of events created by users.

Users participate in events at their own discretion and should take reasonable precautions when meeting people or attending activities organised through the platform.

12. PRIVACY AND PERSONAL INFORMATION

Your use of NEXO is also governed by the NEXO Privacy Policy.

The Privacy Policy explains how personal information may be collected, used, stored, shared and protected.

By using NEXO, you acknowledge that you have had an opportunity to read the Privacy Policy.

Where separate consent is legally required for a particular processing activity, NEXO will seek that consent separately.

13. INTELLECTUAL PROPERTY

NEXO's name, branding, logos, designs, software, interface, visual elements and other platform materials may be protected by intellectual property laws.

You may not copy, modify, distribute, sell or commercially exploit NEXO's protected materials without permission, except where permitted by law.

You may not use NEXO's branding in a way that falsely suggests an official partnership or endorsement.

14. REPORTING AND MODERATION

NEXO may provide tools for reporting users, posts, messages or other content.

You may report content or behaviour that appears to violate these Terms or applicable law.

NEXO may review reports and take reasonable action, including:

• Removing or restricting content.
• Issuing warnings.
• Restricting account features.
• Temporarily suspending accounts.
• Permanently disabling accounts.
• Reporting matters to appropriate authorities where legally required.

NEXO is not required to monitor every item of User Content continuously.

15. ACCOUNT SUSPENSION AND TERMINATION

You may stop using NEXO at any time.

NEXO may suspend, restrict or terminate an account where:

• These Terms are violated.
• Account information is fraudulent.
• The account creates security or legal risks.
• The account is used for harmful or unlawful activities.
• NEXO is required to act by law or a competent authority.

Where reasonably appropriate and legally permitted, NEXO may provide notice or an opportunity to address a violation.

You may request account deletion through the available account settings or designated support process.

Deletion may be subject to applicable legal obligations, security requirements, dispute resolution and backup-retention processes.

16. SERVICE AVAILABILITY AND CHANGES

NEXO aims to provide a reliable Service but does not guarantee uninterrupted or error-free operation.

The Service may occasionally be unavailable due to maintenance, software updates, technical problems, network or infrastructure failures, security incidents or events outside reasonable control.

NEXO may introduce, modify, suspend or discontinue features where reasonably necessary.

17. THIRD-PARTY SERVICES

NEXO may rely on third-party providers for services such as authentication, hosting, storage, communications, security and technical infrastructure.

Third-party services may be subject to their own terms and privacy policies.

NEXO is not responsible for independent third-party services beyond the responsibilities imposed by applicable law.

18. DISCLAIMER

To the extent permitted by applicable law, NEXO is provided on an "as available" basis.

NEXO does not guarantee:

• That the Service will always be available.
• That User Content will always be accurate.
• That every user is genuine or trustworthy.
• That all technical errors can be prevented.
• That every feature will remain available permanently.

Nothing in these Terms excludes rights or protections that cannot legally be excluded.

19. LIMITATION OF LIABILITY

To the extent permitted by applicable law, NEXO will not be liable for indirect or consequential losses arising from use of the Service.

Nothing in these Terms limits liability where such limitation is prohibited by law, including liability that cannot legally be excluded.

You remain responsible for your own conduct and content.

20. INDEMNITY

To the extent permitted by applicable law, you agree to be responsible for claims, losses or expenses arising directly from your unlawful conduct, violation of these Terms or infringement of another person's rights.

This provision does not apply where prohibited by law.

21. CHANGES TO THESE TERMS

NEXO may update these Terms from time to time.

When material changes are made, NEXO may provide notice through the application, website or another appropriate communication method.

The updated version will show its effective date.

Your continued use of NEXO after updated Terms take effect means you accept the revised Terms, where such acceptance is legally valid.

Where fresh consent is legally required, NEXO will request it.

22. GOVERNING LAW AND DISPUTES

These Terms are intended to be interpreted in accordance with the applicable laws of Bangladesh, subject to mandatory legal protections and the jurisdiction of competent courts.

Users may have rights under the laws of their own jurisdiction that cannot be excluded by these Terms.

23. CONTACT AND QUESTIONS

NEXO will publish its official contact and support information through its application or website.

Users may use the published contact channel for questions, complaints, account issues or requests relating to these Terms.

24. ENTIRE AGREEMENT

These Terms and the NEXO Privacy Policy constitute the agreement governing your use of the Service, together with any additional terms presented for specific features.

If any provision is found invalid or unenforceable, the remaining provisions will continue to apply to the extent permitted by law.

Thank you for being part of NEXO.
Your World. Your People.
""".trimIndent()

private val privacyText = """
NEXO – PRIVACY POLICY

1. INTRODUCTION

Welcome to NEXO.

NEXO respects your privacy and is committed to handling personal information responsibly.

This Privacy Policy explains how NEXO may collect, use, store, share, retain and protect personal information when you use the NEXO mobile application, website and related services.

This policy applies to registered users, visitors and anyone who interacts with NEXO.

By using NEXO, you acknowledge that you have had an opportunity to read this Privacy Policy.

Where applicable law requires specific consent for a processing activity, NEXO will request that consent separately.

2. INFORMATION WE MAY COLLECT

The information collected depends on the features you use and the information you choose to provide.

2.1 REGISTRATION INFORMATION

When creating an account, NEXO may collect:

• First name.
• Last name.
• Date of birth.
• Email address.
• Mobile phone number.
• Password or authentication-related information.
• Account verification status.
• Registration and consent records.

Passwords should be handled through the authentication provider's secure authentication mechanisms rather than stored as readable text by NEXO.

2.2 PROFILE INFORMATION

You may provide information such as:

• Profile photograph.
• Cover photograph.
• Biography or introduction.
• Personal interests.
• Other optional profile information.

Some profile information may be visible to other users depending on your privacy settings and the platform's features.

2.3 USER-GENERATED CONTENT

When you use NEXO, you may submit:

• Text posts.
• Photographs.
• Videos.
• Comments.
• Reactions.
• Shared content.
• Albums and memories.
• Group posts.
• Event information.
• Other content you choose to publish.

The visibility of this information depends on the audience and privacy controls available for the relevant feature.

2.4 CONNECTIONS AND SOCIAL ACTIVITY

Depending on available features, NEXO may process information about:

• Friend requests.
• Friends and followers.
• Group memberships.
• Group participation.
• Comments and reactions.
• Event invitations and responses.
• Notifications and interactions.

2.5 MESSAGES

If direct messaging is available and you use it, NEXO may process message content, sender and recipient information, timestamps and related technical information to provide the messaging service and address abuse or security issues.

Do not assume messages are end-to-end encrypted unless NEXO expressly confirms that this feature has been implemented.

2.6 TECHNICAL AND DEVICE INFORMATION

NEXO and its service providers may process limited technical information needed to operate and secure the Service, such as:

• Device type.
• Operating system.
• Application version.
• Network and connection information.
• IP address, where processed by the infrastructure provider.
• Authentication and security logs.
• Error reports and diagnostic information.

The precise information depends on the services and technical features actually enabled.

2.7 LOCATION INFORMATION

NEXO does not claim to continuously track your precise location.

If a feature such as event mapping or location sharing is introduced, it may request location access or allow you to enter a location manually.

Location information should only be processed for the relevant feature and in accordance with applicable law and any required permission or consent.

You can decline device location permission, although certain location-dependent features may then be unavailable.

3. HOW WE USE INFORMATION

NEXO may use personal information for the following purposes:

3.1 ACCOUNT MANAGEMENT

• Creating and maintaining accounts.
• Verifying email addresses or mobile numbers.
• Authenticating users.
• Managing account settings.
• Providing account recovery.
• Preventing duplicate or fraudulent registrations.

3.2 PROVIDING SOCIAL FEATURES

• Displaying profiles.
• Publishing posts.
• Supporting comments and reactions.
• Managing friendships and followers.
• Supporting groups and communities.
• Providing messaging where available.
• Managing events and invitations.
• Delivering notifications.

3.3 SECURITY AND SAFETY

• Detecting suspicious activity.
• Preventing unauthorised access.
• Investigating reports.
• Enforcing platform rules.
• Protecting users and platform infrastructure.
• Responding to security incidents.

3.4 SERVICE IMPROVEMENT

Where implemented and legally permitted, NEXO may use technical and usage information to:

• Identify errors.
• Improve application performance.
• Understand feature reliability.
• Improve usability.
• Develop and maintain platform functionality.

NEXO will not claim to use analytics or tracking tools unless those tools are actually implemented.

3.5 LEGAL COMPLIANCE

NEXO may process information where necessary to comply with applicable laws, respond to lawful requests, protect legal rights, investigate suspected unlawful activities and resolve disputes.

4. LEGAL BASIS FOR PROCESSING

NEXO will process personal information only where an appropriate legal basis exists under applicable law.

Depending on the activity, this may include:

• Your consent.
• Providing a service you requested.
• Compliance with a legal obligation.
• Protecting legitimate interests where permitted by law.
• Other lawful grounds recognised by applicable legislation.

Where consent is required, you may have the right to withdraw it, subject to legal limitations and the consequences explained when consent is requested.

5. CHILDREN'S AND MINORS' PRIVACY

Protecting children and young people is important to NEXO.

NEXO will not knowingly process a child's personal information without the parental or legal guardian consent required by applicable law.

Where applicable law treats individuals under 18 as children, the required consent and safeguards must be in place before their personal information is processed.

Until an appropriate parental or guardian consent process is implemented, NEXO may restrict account registration to adults aged 18 or older.

If NEXO becomes aware that a child's personal information has been collected without required consent, it may take appropriate steps to restrict processing, remove the information or address the issue as required by law.

Parents or legal guardians may use NEXO's published contact channel to raise privacy concerns involving a child.

6. HOW WE SHARE INFORMATION

NEXO does not intend to sell users' personal information.

Information may be shared in the following circumstances, where lawful and necessary.

6.1 WITH OTHER USERS

Information you choose to publish may be visible to other users.

For example:

• Public posts may be visible to a broad audience.
• Group posts may be visible to group members or other permitted users.
• Profile information may be visible according to profile privacy settings.
• Comments and reactions may be visible alongside the relevant content.
• Information shared through messages may be accessible to the intended recipients.

You should carefully consider what you publish.

6.2 SERVICE PROVIDERS

NEXO may use third-party providers to operate the platform.

These may include providers for:

• Authentication.
• Database services.
• Hosting and infrastructure.
• File and media storage.
• Email delivery.
• Security and technical support.
• Other essential platform functions.

These providers may process information on NEXO's behalf under applicable contractual and legal safeguards.

The actual providers and services used may change over time.

6.3 LEGAL AND SAFETY REASONS

NEXO may disclose information where reasonably necessary and legally permitted to comply with a valid legal obligation, respond to lawful requests from authorities, investigate fraud or security incidents, protect users or the public from serious harm, or establish, exercise or defend legal claims.

6.4 BUSINESS TRANSFERS

If NEXO undergoes a merger, restructuring, acquisition or transfer of operations, relevant information may be transferred as part of that process, subject to applicable privacy laws and appropriate safeguards.

7. DATA STORAGE AND SECURITY

NEXO uses third-party technical infrastructure to support its services.

Personal information may be stored in databases, authentication systems and file-storage services used by the platform.

NEXO aims to use reasonable technical and organisational safeguards, which may include:

• Authentication controls.
• Access restrictions.
• Secure communication protocols.
• Database permissions.
• Security monitoring.
• Backup and recovery processes.
• Administrative controls.

No online service can guarantee absolute security.

NEXO will take appropriate steps to respond to security incidents and meet applicable legal notification obligations.

8. INTERNATIONAL DATA TRANSFERS

Depending on the infrastructure and service providers used, personal information may be processed or stored in countries other than the country where you live.

Where personal information is transferred across borders, NEXO will take steps required by applicable law to ensure appropriate safeguards and lawful processing.

The actual hosting region and relevant service-provider arrangements should be reflected in an updated version of this policy once verified.

9. DATA RETENTION

NEXO will retain personal information only for as long as reasonably necessary for the purposes described in this policy or as required by applicable law.

Retention periods may depend on:

• Whether your account remains active.
• The type of information.
• The purpose for which it was collected.
• Security and fraud-prevention requirements.
• Legal obligations.
• Dispute resolution.
• Backup and recovery requirements.

When information is no longer required, NEXO will take reasonable steps to delete, anonymise or securely dispose of it, subject to applicable legal requirements.

10. ACCOUNT DELETION

You may request deletion of your NEXO account through available account settings or the designated contact process.

When an account deletion request is processed, NEXO will take appropriate steps to delete or anonymise personal information associated with the account, subject to applicable law.

Some information may need to be retained for a limited period where required for:

• Legal compliance.
• Security investigations.
• Fraud prevention.
• Dispute resolution.
• Protection of legal rights.
• Backup and recovery processes.

Content already shared with other users may have been copied, saved or redistributed by those users. Deleting your account may not remove independent copies outside NEXO's control.

NEXO should provide an appropriate deletion process and explain any applicable retention exceptions.

11. YOUR PRIVACY RIGHTS

Subject to applicable law, you may have rights to:

• Request access to personal information held about you.
• Request correction of inaccurate information.
• Request deletion of personal information.
• Withdraw consent where processing is based on consent.
• Object to certain processing activities.
• Request information about how your data is used or shared.
• Raise a complaint about the handling of your personal information.

To exercise these rights, use the privacy contact channel published by NEXO.

NEXO may need to verify your identity before processing a request.

Some requests may be limited where the law permits or requires continued processing.

12. COOKIES AND SIMILAR TECHNOLOGIES

If NEXO provides a website, it may use cookies or similar technologies where necessary for:

• Login sessions.
• Security.
• Website functionality.
• User preferences.
• Other disclosed purposes.

Any non-essential cookies or tracking technologies that require consent will be used only in accordance with applicable law.

The Android application may use device or application technologies that serve similar technical purposes.

13. NOTIFICATIONS

NEXO may send notifications about:

• Account activity.
• Friend requests.
• Comments and reactions.
• Messages.
• Group activity.
• Events.
• Security matters.
• Important service updates.

You may be able to manage certain notifications through application settings or your device settings.

Essential security or account-related communications may still be sent where necessary.

14. THIRD-PARTY LINKS AND SERVICES

NEXO may contain links to external websites or third-party services.

Those services operate independently and may have their own privacy policies.

NEXO is not responsible for the privacy practices of external websites or services that it does not control.

You should review their policies before providing personal information.

15. CHANGES TO THIS PRIVACY POLICY

NEXO may update this Privacy Policy when its services, technologies or legal obligations change.

Material changes may be communicated through the application, website or another appropriate method.

The updated policy will display its effective date.

Where fresh consent is legally required, NEXO will request it before carrying out the relevant processing activity.

16. COMPLAINTS AND PRIVACY QUESTIONS

If you have a question, concern or complaint about how NEXO handles your personal information, you may use the privacy contact channel published through the NEXO application or website.

NEXO will review privacy concerns and respond in accordance with applicable legal requirements.

17. APPLICABLE LAW

This Privacy Policy is intended to operate in accordance with applicable data protection and privacy laws, including relevant laws of Bangladesh.

Where mandatory privacy protections apply in your jurisdiction, this policy does not remove or reduce those protections.

18. FINAL STATEMENT

NEXO is committed to building a community platform where people can connect and communicate while having meaningful information about how their personal information is handled.

We encourage users to review their privacy settings, share information responsibly and contact NEXO through its published privacy channel if they have concerns.

NEXO – Your World. Your People.
""".trimIndent()
