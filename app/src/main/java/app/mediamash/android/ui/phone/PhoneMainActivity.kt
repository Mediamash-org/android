package app.mediamash.android.ui.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.mediamash.android.MediaMashApp
import app.mediamash.android.data.EpisodeSummary
import app.mediamash.android.data.HomeResponse
import app.mediamash.android.data.MediaSummary
import app.mediamash.android.data.MovieDetails
import app.mediamash.android.data.SeasonEpisodesResponse
import app.mediamash.android.data.SeasonSummary
import app.mediamash.android.data.SeriesDetails
import app.mediamash.android.player.PlayerActivity
import app.mediamash.android.session.ContinueWatchingStore
import app.mediamash.android.session.DEFAULT_BASE_URL
import app.mediamash.android.session.SessionState
import app.mediamash.android.session.WatchProgress
import app.mediamash.android.ui.theme.MediaMashTheme
import app.mediamash.android.ui.theme.MmBlack
import app.mediamash.android.ui.theme.MmMuted
import app.mediamash.android.ui.theme.MmRed
import app.mediamash.android.ui.theme.MmSurface
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

class PhoneMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MediaMashApp
        setContent {
            MediaMashTheme {
                PhoneRoot(app)
            }
        }
    }
}

private sealed class Tab(val route: String, val label: String) {
    data object Home : Tab("home", "Home")
    data object Movies : Tab("movies", "Movies")
    data object Series : Tab("series", "Series")
    data object Search : Tab("search", "Search")
    data object Settings : Tab("settings", "Settings")
}

@Composable
private fun PhoneRoot(app: MediaMashApp) {
    val session by app.container.sessionState.collectAsState()
    var splashDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1200)
        splashDone = true
    }

    when {
        !splashDone -> SplashPane()
        !session.onboarded || session.users.isEmpty() -> OnboardingPane(app, session)
        session.activeUserId == null -> ProfilePickerPane(app, session)
        else -> MainShell(app, session)
    }
}

@Composable
private fun SplashPane() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1A0506), MmBlack, Color(0xFF0A0A0A)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "MEDIAMASH",
                color = MmRed,
                fontSize = 42.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp,
            )
            Text(
                "Your private cinema",
                color = MmMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

private val PROFILE_COLORS = listOf(
    "#E50914", "#46D369", "#3D8BFD", "#F5C518", "#A855F7", "#F97316", "#14B8A6", "#EC4899",
)

@Composable
private fun OnboardingPane(app: MediaMashApp, session: SessionState) {
    var step by remember { mutableIntStateOf(0) }
    var url by remember {
        mutableStateOf(
            session.apiBaseUrl.takeUnless {
                it.isBlank() || (!session.onboarded && it == DEFAULT_BASE_URL)
            }.orEmpty(),
        )
    }
    var name by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1A0506), MmBlack)),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
        ) {
            Text("MEDIAMASH", color = MmRed, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Spacer(Modifier.height(28.dp))

            when (step) {
                0 -> {
                    Text("Connect your server", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Point the app at your OMSS backend. You can change this later in Settings.",
                        color = MmMuted,
                        modifier = Modifier.padding(top = 10.dp, bottom = 28.dp),
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Server URL") },
                        placeholder = { Text("http://192.168.50.2:3000") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = fieldColors(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Text(
                        "Phone/TV on Wi-Fi: http://YOUR_PC_IP:3000\nAndroid emulator: http://10.0.2.2:3000",
                        color = MmMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    error?.let {
                        Text(it, color = MmRed, modifier = Modifier.padding(top = 12.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (url.isBlank()) {
                                error = "Enter a server URL"
                                return@Button
                            }
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    val applied = app.container.applyApiBaseUrl(url)
                                    url = applied
                                    app.container.catalogRepository.home()
                                    step = 1
                                } catch (e: Exception) {
                                    error = friendlyConnectError(e, url)
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = MmRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                else -> {
                    Text("Create a profile", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Pick a name and color for who's watching.",
                        color = MmMuted,
                        modifier = Modifier.padding(top = 10.dp, bottom = 28.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .align(Alignment.CenterHorizontally)
                            .clip(CircleShape)
                            .background(Color(android.graphics.Color.parseColor(PROFILE_COLORS[colorIndex]))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            name.trim().take(1).ifBlank { "?" }.uppercase(Locale.US),
                            color = Color.White,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile name") },
                        placeholder = { Text("Alex") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = fieldColors(),
                        shape = RoundedCornerShape(14.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("Color", color = MmMuted, fontSize = 13.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PROFILE_COLORS.forEachIndexed { index, hex ->
                            val selected = index == colorIndex
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape,
                                    )
                                    .clickable { colorIndex = index },
                            )
                        }
                    }
                    error?.let {
                        Text(it, color = MmRed, modifier = Modifier.padding(top = 12.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            busy = true
                            error = null
                            scope.launch {
                                try {
                                    // Temporarily set preferred color by adding then we need color in addProfile
                                    app.container.sessionRepository.addProfile(
                                        name = name.ifBlank { "Me" },
                                        color = PROFILE_COLORS[colorIndex],
                                    )
                                } catch (e: Exception) {
                                    error = e.message
                                } finally {
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = MmRed),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Start watching", fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(
                        onClick = { step = 0 },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text("Back", color = MmMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfilePickerPane(app: MediaMashApp, session: SessionState) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(session.users.size % PROFILE_COLORS.size) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A0506), MmBlack))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            Text("Who's watching?", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text(
                "Choose a profile or create a new one",
                color = MmMuted,
                modifier = Modifier.padding(top = 8.dp, bottom = 36.dp),
            )

            if (!adding) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    session.users.forEach { user ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                scope.launch { app.container.sessionRepository.selectProfile(user.id) }
                            },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(user.color)))
                                    .border(2.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    user.name.take(1).uppercase(Locale.US),
                                    color = Color.White,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                user.name,
                                color = Color.White,
                                modifier = Modifier.padding(top = 10.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { adding = true },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(MmSurface)
                                .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("+", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Add", color = MmMuted, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(Color(android.graphics.Color.parseColor(PROFILE_COLORS[colorIndex]))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name.trim().take(1).ifBlank { "+" }.uppercase(Locale.US),
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = fieldColors(),
                    shape = RoundedCornerShape(14.dp),
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PROFILE_COLORS.forEachIndexed { index, hex ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(hex)))
                                .border(
                                    width = if (index == colorIndex) 3.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape,
                                )
                                .clickable { colorIndex = index },
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = {
                        scope.launch {
                            app.container.sessionRepository.addProfile(
                                name = name.ifBlank { "Profile" },
                                color = PROFILE_COLORS[colorIndex],
                            )
                            adding = false
                            name = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MmRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Text("Create profile", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { adding = false }) {
                    Text("Cancel", color = MmMuted)
                }
            }
        }
    }
}

@Composable
private fun MainShell(app: MediaMashApp, session: SessionState) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val tabs = listOf(Tab.Home, Tab.Movies, Tab.Series, Tab.Search, Tab.Settings)
    val hideBar = route.startsWith("movieDetail/") || route.startsWith("seriesDetail/")

    Scaffold(
        containerColor = MmBlack,
        bottomBar = {
            if (!hideBar) {
                NavigationBar(containerColor = MmSurface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route || (tab == Tab.Home && route == "home"),
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    when (tab) {
                                        Tab.Home -> Icons.Default.Home
                                        Tab.Movies -> Icons.Default.Movie
                                        Tab.Series -> Icons.Default.Tv
                                        Tab.Search -> Icons.Default.Search
                                        Tab.Settings -> Icons.Default.Settings
                                    },
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MmRed,
                                selectedTextColor = Color.White,
                                unselectedIconColor = MmMuted,
                                unselectedTextColor = MmMuted,
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding),
        ) {
            composable("home") { HomeScreen(app) { id, type -> openDetails(nav, id, type) } }
            composable("movies") {
                CatalogScreen(app, movies = true) { id, _ -> openDetails(nav, id, "movie") }
            }
            composable("series") {
                CatalogScreen(app, movies = false) { id, _ -> openDetails(nav, id, "series") }
            }
            composable("search") { SearchScreen(app) { id, type -> openDetails(nav, id, type) } }
            composable("settings") { SettingsScreen(app, session) }
            composable(
                "movieDetail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                key(id) {
                    MovieDetailsScreen(app, id) { sid, type -> openDetails(nav, sid, type) }
                }
            }
            composable(
                "seriesDetail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                key(id) {
                    SeriesDetailsScreen(app, id) { sid, type -> openDetails(nav, sid, type) }
                }
            }
        }
    }
}

private fun openDetails(nav: androidx.navigation.NavHostController, id: String, type: String) {
    val cleaned = id.trim()
    if (cleaned.isEmpty()) return
    val route = if (type.equals("series", ignoreCase = true) || type.equals("tv", ignoreCase = true)) {
        "seriesDetail/$cleaned"
    } else {
        "movieDetail/$cleaned"
    }
    nav.navigate(route)
}

@Composable
private fun HomeScreen(app: MediaMashApp, onOpen: (String, String) -> Unit) {
    var data by remember { mutableStateOf<HomeResponse?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    val continueWatching by app.container.continueWatching.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(app.container.sessionState.value.apiBaseUrl) {
        loading = true
        error = null
        runCatching { app.container.catalogRepository.home() }
            .onSuccess { data = it }
            .onFailure { error = it.message }
        loading = false
    }

    when {
        loading -> CenterLoading()
        error != null -> CenterMessage(error!!)
        data != null -> {
            val home = data!!
            LazyColumn(modifier = Modifier.fillMaxSize().background(MmBlack)) {
                item {
                    HeroBanner(home.hero) {
                        home.hero?.let { onOpen(it.id, it.type) }
                    }
                }
                if (continueWatching.isNotEmpty()) {
                    item {
                        Text(
                            "Continue Watching",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(continueWatching, key = { ContinueWatchingStore.progressKey(it) }) { item ->
                                ContinueWatchingCard(
                                    item = item,
                                    onClick = {
                                        if (item.type == "series") {
                                            context.startActivity(
                                                PlayerActivity.episodeIntent(
                                                    context,
                                                    item.id,
                                                    item.season ?: 1,
                                                    item.episode ?: 1,
                                                    item.title,
                                                    poster = item.poster,
                                                    backdrop = item.backdrop,
                                                    startPositionMs = item.positionMs,
                                                ),
                                            )
                                        } else {
                                            context.startActivity(
                                                PlayerActivity.movieIntent(
                                                    context,
                                                    item.id,
                                                    item.title,
                                                    poster = item.poster,
                                                    backdrop = item.backdrop,
                                                    startPositionMs = item.positionMs,
                                                ),
                                            )
                                        }
                                    },
                                    onOpenDetails = { onOpen(item.id, item.type) },
                                )
                            }
                        }
                    }
                }
                items(home.sections, key = { it.id }) { section ->
                    Text(
                        section.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(section.items, key = { "${it.type}:${it.id}" }) { item ->
                            PosterCard(item) { onOpen(item.id, item.type) }
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun CatalogScreen(
    app: MediaMashApp,
    movies: Boolean,
    onOpen: (String, String) -> Unit,
) {
    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(movies, app.container.sessionState.value.apiBaseUrl) {
        loading = true
        runCatching {
            if (movies) app.container.catalogRepository.movies()
            else app.container.catalogRepository.series()
        }.onSuccess { items = it.items }
            .onFailure { error = it.message }
        loading = false
    }

    when {
        loading -> CenterLoading()
        error != null -> CenterMessage(error!!)
        else -> LazyColumn(modifier = Modifier.fillMaxSize().background(MmBlack).padding(16.dp)) {
            item {
                Text(
                    if (movies) "Movies" else "Series",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(16.dp))
            }
            items(items.chunked(3), key = { row -> row.joinToString("|") { it.id } }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { item ->
                        key(item.id) {
                            Box(modifier = Modifier.weight(1f)) {
                                PosterCard(item, modifier = Modifier.fillMaxWidth()) {
                                    onOpen(item.id, if (movies) "movie" else "series")
                                }
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(app: MediaMashApp, onOpen: (String, String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<MediaSummary>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize().background(MmBlack).padding(16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                if (it.length >= 2) {
                    loading = true
                    scope.launch {
                        runCatching { app.container.catalogRepository.search(it) }
                            .onSuccess { items = it.items }
                        loading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search titles") },
            colors = fieldColors(),
            singleLine = true,
        )
        Spacer(Modifier.height(16.dp))
        if (loading) CircularProgressIndicator(color = MmRed)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items) { item -> PosterCard(item) { onOpen(item.id, item.type) } }
        }
    }
}

@Composable
private fun SettingsScreen(app: MediaMashApp, session: SessionState) {
    var url by remember { mutableStateOf(session.apiBaseUrl) }
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize().background(MmBlack).padding(16.dp)) {
        Text("Settings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Server URL") },
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors(),
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                scope.launch {
                    runCatching {
                        val applied = app.container.applyApiBaseUrl(url)
                        url = applied
                        app.container.catalogRepository.home()
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MmRed),
        ) { Text("Save server") }
        Spacer(Modifier.height(24.dp))
        Text("Signed in as ${session.users.find { it.id == session.activeUserId }?.name ?: "?"}", color = MmMuted)
        TextButton(onClick = { scope.launch { app.container.sessionRepository.selectProfile(null) } }) {
            Text("Switch profile", color = MmRed)
        }
    }
}

@Composable
private fun MovieDetailsScreen(
    app: MediaMashApp,
    id: String,
    onOpenSimilar: (String, String) -> Unit,
) {
    var details by remember { mutableStateOf<MovieDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(id) {
        details = null
        error = null
        runCatching { app.container.catalogRepository.movie(id) }
            .onSuccess { details = it }
            .onFailure { error = it.message }
    }

    when {
        details == null && error == null -> CenterLoading()
        details == null -> CenterMessage(error ?: "Not found")
        else -> {
            val d = details!!
            LazyColumn(modifier = Modifier.fillMaxSize().background(MmBlack)) {
                item {
                    DetailsHero(
                        title = d.title,
                        imageUrl = d.backdrop ?: d.poster,
                        meta = listOfNotNull(
                            d.year?.toString(),
                            d.runtime?.let { "${it}m" },
                            d.rating?.let { "\u2605 ${"%.1f".format(it)}" },
                            d.genres?.take(3)?.joinToString(" \u00B7 "),
                        ).joinToString(" \u00B7 "),
                        description = d.description.orEmpty(),
                        playLabel = "Play",
                        onPlay = {
                            context.startActivity(
                                PlayerActivity.movieIntent(
                                    context,
                                    d.id,
                                    d.title,
                                    poster = d.poster,
                                    backdrop = d.backdrop,
                                ),
                            )
                        },
                    )
                }
                if (d.recommendations.isNotEmpty()) {
                    item {
                        SimilarContentRow(
                            items = d.recommendations,
                            onOpen = onOpenSimilar,
                        )
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun SeriesDetailsScreen(
    app: MediaMashApp,
    id: String,
    onOpenSimilar: (String, String) -> Unit,
) {
    var details by remember { mutableStateOf<SeriesDetails?>(null) }
    var seasonData by remember { mutableStateOf<SeasonEpisodesResponse?>(null) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    var episodesLoading by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(id) {
        details = null
        seasonData = null
        error = null
        runCatching { app.container.catalogRepository.seriesDetails(id) }
            .onSuccess { series ->
                details = series
                val seasons = usableSeasons(series.seasons)
                selectedSeason = seasons.firstOrNull()?.seasonNumber
                    ?: series.seasons.firstOrNull()?.seasonNumber
                    ?: 1
            }
            .onFailure { error = it.message }
    }

    LaunchedEffect(id, selectedSeason, details?.id) {
        if (details == null) return@LaunchedEffect
        episodesLoading = true
        runCatching { app.container.catalogRepository.seasonEpisodes(id, selectedSeason) }
            .onSuccess { seasonData = it }
            .onFailure { seasonData = null }
        episodesLoading = false
    }

    when {
        details == null && error == null -> CenterLoading()
        details == null -> CenterMessage(error ?: "Not found")
        else -> {
            val d = details!!
            val seasons = usableSeasons(d.seasons).ifEmpty { d.seasons }
            val firstEp = seasonData?.episodes?.firstOrNull()
            LazyColumn(modifier = Modifier.fillMaxSize().background(MmBlack)) {
                item {
                    DetailsHero(
                        title = d.title,
                        imageUrl = d.backdrop ?: d.poster,
                        meta = listOfNotNull(
                            d.year?.toString(),
                            d.numberOfSeasons.takeIf { it > 0 }?.let { "$it seasons" },
                            d.rating?.let { "\u2605 ${"%.1f".format(it)}" },
                            d.genres?.take(3)?.joinToString(" \u00B7 "),
                        ).joinToString(" \u00B7 "),
                        description = d.description.orEmpty(),
                        playLabel = firstEp?.let { "Play S${it.seasonNumber}E${it.episodeNumber}" } ?: "Play",
                        onPlay = {
                            val ep = firstEp ?: return@DetailsHero
                            context.startActivity(
                                PlayerActivity.episodeIntent(
                                    context,
                                    d.id,
                                    ep.seasonNumber,
                                    ep.episodeNumber,
                                    "${d.title} \u00B7 S${ep.seasonNumber}E${ep.episodeNumber}",
                                    ep.streamPath,
                                    poster = d.poster,
                                    backdrop = d.backdrop ?: ep.thumbnail,
                                ),
                            )
                        },
                    )
                }

                item {
                    Text(
                        "Episodes",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    if (seasons.isNotEmpty()) {
                        SeasonSelectorRow(
                            seasons = seasons,
                            selected = selectedSeason,
                            onSelect = { selectedSeason = it },
                        )
                    }
                }

                when {
                    episodesLoading -> item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = MmRed, modifier = Modifier.size(28.dp))
                        }
                    }
                    seasonData?.episodes.isNullOrEmpty() -> item {
                        Text(
                            "No episodes for this season",
                            color = MmMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                    else -> items(seasonData!!.episodes, key = { it.id }) { ep ->
                        EpisodeRow(ep) {
                            context.startActivity(
                                PlayerActivity.episodeIntent(
                                    context,
                                    d.id,
                                    ep.seasonNumber,
                                    ep.episodeNumber,
                                    "${d.title} \u00B7 S${ep.seasonNumber}E${ep.episodeNumber}",
                                    ep.streamPath,
                                    poster = d.poster,
                                    backdrop = d.backdrop ?: ep.thumbnail,
                                ),
                            )
                        }
                    }
                }

                if (d.recommendations.isNotEmpty()) {
                    item {
                        SimilarContentRow(
                            items = d.recommendations,
                            onOpen = onOpenSimilar,
                        )
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

private fun usableSeasons(seasons: List<SeasonSummary>): List<SeasonSummary> =
    seasons.filter { it.seasonNumber > 0 }.ifEmpty { seasons }

@Composable
private fun DetailsHero(
    title: String,
    imageUrl: String?,
    meta: String,
    description: String,
    playLabel: String,
    onPlay: () -> Unit,
) {
    Column {
        Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, MmBlack))),
            )
        }
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (meta.isNotBlank()) {
                Text(meta, color = MmMuted, modifier = Modifier.padding(top = 6.dp))
            }
            if (description.isNotBlank()) {
                Text(description, color = Color.White, modifier = Modifier.padding(top = 12.dp))
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = MmRed),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(playLabel)
            }
        }
    }
}

@Composable
private fun SeasonSelectorRow(
    seasons: List<SeasonSummary>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        seasons.forEach { season ->
            val active = season.seasonNumber == selected
            val label = season.name.takeIf { it.isNotBlank() && !it.equals("Season ${season.seasonNumber}", true) }
                ?: "Season ${season.seasonNumber}"
            Text(
                text = label,
                color = if (active) Color.White else MmMuted,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (active) MmRed else MmSurface)
                    .border(
                        width = if (active) 0.dp else 1.dp,
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(20.dp),
                    )
                    .clickable { onSelect(season.seasonNumber) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun EpisodeRow(ep: EpisodeSummary, onPlay: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(128.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(MmSurface),
        ) {
            AsyncImage(
                model = ep.thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("E${ep.episodeNumber}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                ep.title.ifBlank { "Episode ${ep.episodeNumber}" },
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                ep.runtime?.let { "${it}m" },
                ep.airDate,
            ).joinToString(" \u00B7 ")
            if (meta.isNotBlank()) {
                Text(meta, color = MmMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (!ep.description.isNullOrBlank()) {
                Text(
                    ep.description,
                    color = MmMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Icon(
            Icons.Default.PlayArrow,
            contentDescription = "Play",
            tint = Color.White,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun SimilarContentRow(
    items: List<MediaSummary>,
    onOpen: (String, String) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 20.dp)) {
        Text(
            "More like this",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items, key = { "${it.type}:${it.id}" }) { item ->
                PosterCard(item) { onOpen(item.id, item.type) }
            }
        }
    }
}

@Composable
private fun HeroBanner(hero: MediaSummary?, onPlay: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp)
            .background(MmSurface),
    ) {
        if (hero != null) {
            AsyncImage(
                model = hero.backdrop ?: hero.poster,
                contentDescription = hero.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, MmBlack))),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
            ) {
                Text("MEDIAMASH", color = MmRed, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(hero.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = Color.White)) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                    Spacer(Modifier.width(6.dp))
                    Text("Play", color = Color.Black)
                }
            }
        } else {
            Text("MediaMash", color = Color.White, modifier = Modifier.align(Alignment.Center), fontSize = 28.sp)
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: WatchProgress,
    onClick: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(140.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(MmSurface),
        ) {
            AsyncImage(
                model = item.poster ?: item.backdrop,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction.coerceIn(0.02f, 1f))
                        .height(4.dp)
                        .background(MmRed),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(onClick = onOpenDetails)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text("Info", color = Color.White, fontSize = 10.sp)
            }
        }
        Text(
            item.title,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
        val subtitle = when {
            item.season != null && item.episode != null ->
                "S${item.season}E${item.episode} \u00B7 ${formatWatchTime(item.positionMs)}"
            else -> formatWatchTime(item.positionMs)
        }
        Text(subtitle, color = MmMuted, fontSize = 11.sp)
    }
}

private fun formatWatchTime(ms: Long): String {
    val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms.coerceAtLeast(0L))
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return if (hours > 0) String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.US, "%d:%02d", minutes, seconds)
}

@Composable
private fun PosterCard(
    item: MediaSummary,
    modifier: Modifier = Modifier.width(110.dp),
    onClick: () -> Unit,
) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = item.poster,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(MmSurface),
        )
        Text(
            item.title,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun CenterLoading() {
    Box(Modifier.fillMaxSize().background(MmBlack), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MmRed)
    }
}

@Composable
private fun CenterMessage(msg: String) {
    Box(Modifier.fillMaxSize().background(MmBlack).padding(24.dp), contentAlignment = Alignment.Center) {
        Text(msg, color = MmMuted)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = MmRed,
    unfocusedBorderColor = MmMuted,
    focusedLabelColor = MmRed,
    unfocusedLabelColor = MmMuted,
    cursorColor = MmRed,
)

private fun friendlyConnectError(error: Throwable, typedUrl: String): String {
    val detail = error.message.orEmpty()
    val hint = buildString {
        append("Could not reach the server")
        if (typedUrl.isNotBlank()) append(" at \"$typedUrl\"")
        append('.')
        if (detail.contains("10.0.2.2", ignoreCase = true)) {
            append(" The app was still using the emulator default - try again with this build.")
        }
        if (!typedUrl.contains("://") && typedUrl.isNotBlank()) {
            append(" Tip: include http:// (example http://192.168.50.2:3000).")
        }
        if (detail.isNotBlank()) append("\n\n").append(detail)
    }
    return hint
}
