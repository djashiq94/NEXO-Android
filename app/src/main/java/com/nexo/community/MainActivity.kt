package com.nexo.community

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.auth.auth

private val NexoBlue = Color(0xFF356AE6)
private val NexoPurple = Color(0xFF7652D6)
private val NexoTeal = Color(0xFF16A6A1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NexoApp()
        }
    }
}

private enum class Tab(val label: String) {
    Home("Home"),
    Discover("Discover"),
    Groups("Groups"),
    Notifications("Alerts"),
    Profile("Profile")
}

@Composable
private fun NexoApp() {

    var selected by remember { mutableStateOf(Tab.Home) }
    var dark by remember { mutableStateOf(false) }

    var authenticated by remember {
        mutableStateOf(
            NexoSupabase.client.auth.currentSessionOrNull() != null
        )
    }

    val colorScheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF9CB8FF),
            secondary = Color(0xFFC3A9FF),
            background = Color(0xFF10131B),
            surface = Color(0xFF191E29)
        )
    } else {
        lightColorScheme(
            primary = NexoBlue,
            secondary = NexoPurple,
            tertiary = NexoTeal,
            background = Color(0xFFF6F7FB),
            surface = Color.White
        )
    }

    MaterialTheme(colorScheme = colorScheme) {

        if (!authenticated) {

            AuthScreen(
                onAuthenticated = {
                    authenticated = true
                }
            )

        } else {

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,

                bottomBar = {
                    NavigationBar {
                        Tab.values().forEach { tab ->

                            NavigationBarItem(
                                selected = selected == tab,
                                onClick = { selected = tab },

                                icon = {
                                    Icon(
                                        when (tab) {
                                            Tab.Home -> Icons.Default.Home
                                            Tab.Discover -> Icons.Default.Explore
                                            Tab.Groups -> Icons.Default.Groups
                                            Tab.Notifications -> Icons.Default.Notifications
                                            Tab.Profile -> Icons.Default.Person
                                        },
                                        contentDescription = tab.label
                                    )
                                },

                                label = {
                                    Text(tab.label)
                                }
                            )
                        }
                    }
                }

            ) { padding ->

                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {

                    NexoTopBar(
                        dark = dark,
                        onThemeToggle = {
                            dark = !dark
                        }
                    )

                    when (selected) {

                        Tab.Home -> FeedScreen()

                        Tab.Discover -> SimpleScreen(
                            "Discover NEXO",
                            "Find people, communities, events and topics.",
                            Icons.Default.Explore
                        )

                        Tab.Groups -> SimpleScreen(
                            "Your communities",
                            "Groups and community spaces will appear here.",
                            Icons.Default.Groups
                        )

                        Tab.Notifications -> SimpleScreen(
                            "Notifications",
                            "Friend requests, replies, reactions and updates will appear here.",
                            Icons.Default.Notifications
                        )

                        Tab.Profile -> ProfileScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun NexoTopBar(
    dark: Boolean,
    onThemeToggle: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 18.dp, vertical = 12.dp),

        verticalAlignment = Alignment.CenterVertically
    ) {

        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(NexoBlue, NexoPurple)
                    )
                ),

            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.AllInclusive,
                null,
                tint = Color.White
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(Modifier.weight(1f)) {

            Text(
                "NEXO",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 21.sp,
                color = MaterialTheme.colorScheme.onSurface,
                letterSpacing = 1.sp
            )

            Text(
                "Your World. Your People.",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onThemeToggle
        ) {
            Icon(
                if (dark) Icons.Default.LightMode
                else Icons.Default.DarkMode,
                contentDescription = "Toggle appearance"
            )
        }

        IconButton(onClick = {}) {
            Icon(
                Icons.Default.Search,
                contentDescription = "Search"
            )
        }
    }
}

private data class DemoPost(
    val name: String,
    val handle: String,
    val time: String,
    val text: String,
    val initials: String,
    val likes: String,
    val comments: String
)

@Composable
private fun FeedScreen() {

    var draft by remember {
        mutableStateOf("")
    }

    val posts = listOf(

        DemoPost(
            "NEXO Community",
            "@nexo",
            "Just now",
            "Welcome to NEXO — a place to connect with friends, family and communities. This is a sample preview post.",
            "N",
            "128",
            "24"
        ),

        DemoPost(
            "Ayesha Rahman",
            "@ayesha",
            "2 hours ago",
            "A little progress every day adds up to something wonderful. What is everyone working on this week?",
            "A",
            "46",
            "8"
        ),

        DemoPost(
            "Travel & Discovery",
            "@travelcommunity",
            "Yesterday",
            "Share your favorite places, travel memories and local recommendations with the community.",
            "T",
            "73",
            "15"
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),

        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 14.dp,
            bottom = 20.dp
        ),

        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        item {

            Card(
                shape = RoundedCornerShape(20.dp),

                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {

                Column(Modifier.padding(15.dp)) {

                    Text(
                        "Your community, together.",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "See what's happening across your NEXO world.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("What's on your mind?")
                        },
                        minLines = 2,
                        shape = RoundedCornerShape(15.dp)
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        AssistChip(
                            onClick = {},
                            label = { Text("Photo") },
                            leadingIcon = {
                                Icon(Icons.Default.Image, null)
                            }
                        )

                        Spacer(Modifier.width(7.dp))

                        AssistChip(
                            onClick = {},
                            label = { Text("Video") },
                            leadingIcon = {
                                Icon(Icons.Default.Videocam, null)
                            }
                        )

                        Spacer(Modifier.weight(1f))

                        Button(
                            onClick = {
                                // Backend publishing will be added later.
                            },
                            enabled = draft.isNotBlank()
                        ) {
                            Text("Post")
                        }
                    }

                    Text(
                        "Preview only: publishing will be connected to the NEXO backend.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                "Your feed",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(posts) { post ->
            PostCard(post)
        }

        item {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {

                Text(
                    "This starter build uses sample content. Live feeds, messaging, uploads and notifications require backend integration.",
                    Modifier.padding(15.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PostCard(post: DemoPost) {

    var liked by remember {
        mutableStateOf(false)
    }

    Card(
        shape = RoundedCornerShape(20.dp),

        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(Modifier.padding(15.dp)) {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Avatar(post.initials)

                Spacer(Modifier.width(10.dp))

                Column(Modifier.weight(1f)) {

                    Text(
                        post.name,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        "${post.handle} · ${post.time}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = {}) {
                    Icon(
                        Icons.Default.MoreHoriz,
                        contentDescription = "More post options"
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                post.text,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            Spacer(Modifier.height(13.dp))

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp),

                verticalAlignment = Alignment.CenterVertically
            ) {

                TextButton(
                    onClick = {
                        liked = !liked
                    }
                ) {

                    Icon(
                        if (liked) Icons.Default.Favorite
                        else Icons.Default.FavoriteBorder,

                        null,

                        tint = if (liked) Color(0xFFE25378)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(
                        if (liked) "Liked" else "Like"
                    )
                }

                TextButton(onClick = {}) {

                    Icon(
                        Icons.Default.ModeComment,
                        null
                    )

                    Spacer(Modifier.width(5.dp))

                    Text(post.comments)
                }

                TextButton(onClick = {}) {

                    Icon(
                        Icons.Default.Share,
                        null
                    )

                    Spacer(Modifier.width(5.dp))

                    Text("Share")
                }
            }

            Text(
                "${post.likes} reactions · ${post.comments} comments",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun Avatar(initials: String) {

    Box(
        Modifier
            .size(43.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(NexoPurple, NexoBlue)
                )
            ),

        contentAlignment = Alignment.Center
    ) {

        Text(
            initials,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SimpleScreen(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),

        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Icon(
            icon,
            null,
            modifier = Modifier.size(54.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(15.dp))

        Text(
            title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            description,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))

        Text(
            "This module is planned for the next development phase.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileScreen() {

    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp),

        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(Modifier.height(35.dp))

        Box(
            Modifier
                .size(92.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(NexoBlue, NexoTeal)
                    )
                ),

            contentAlignment = Alignment.Center
        ) {

            Icon(
                Icons.Default.Person,
                null,
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(Modifier.height(15.dp))

        Text(
            "Your NEXO profile",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Profile setup and account sign-in are coming in the next phase.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(22.dp))

        OutlinedButton(onClick = {}) {
            Text("Account settings")
        }
    }
}
