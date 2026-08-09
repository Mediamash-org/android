package app.mediamash.android.ui.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier.Modifier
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
import app.mediamash.android.data.HomeResponse
import app.mediamash.android.data.MediaSummary
import app.mediamash.android.data.MovieDetails
import app.mediamash.android.player.PlayerActivity
import app.mediamash.android.session.DEFAULT_BASE_URL
import app.mediamash.android.session.SessionState
import app.mediamash.android.ui.theme.MediaMashTheme
import app.mediamash.android.ui.theme.MmBlack
import app.mediamash.android.ui.theme.MmMuted
import app.mediamash.android.ui.theme.MmRed
import app.mediamash.android.ui.theme.MmSurface
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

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
            .background(MmBlack),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "MEDIAMASH",
            color = MmRed,
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 4.sp,
        )
    }
}

@Composable
private fun OnboardingPane(app: MediaMashApp, session: SessionState) {
    var url by remember { mutableStateOf(session.apiBaseUrl.ifBlank { DEFAULT_BASE_URL }) }
    var name by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MmBlack)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Welcome to MediaMash", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Connect to your OMSS backend", color = MmMuted, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Server URL") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = fieldColors(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Profile name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            colors = fieldColors(),
        )
        error?.let {
            Text(it, color = MmRed, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        app.container.sessionRepository.setApiBaseUrl(url)
                        app.container.invalidateApi()
                        app.container.sessionRepository.addProfile(name.ifBlank { "Me" })
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = MmRed),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            else Text("Continue")
        }
        Text(
            "Emulator tip: use http://10.0.2.2:3000 for a backend on your PC.",
            color = MmMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun ProfilePickerPane(app: MediaMashApp, session: SessionState) {
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MmBlack)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Who's watching?", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            session.users.forEach { user ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        scope.launch { app.container.sessionRepository.selectProfile(user.id) }
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color(android.graphics.Color.parseColor(user.color))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(user.name.take(1).uppercase(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(user.name, color = Color.White, modifier = Modifier.padding(top = 8.dp))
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
    val hideBar = route.startsWith("movie/")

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
            composable("home") { HomeScreen(app) { id -> nav.navigate("movie/$id") } }
            composable("movies") { CatalogScreen(app, movies = true) { id, type -> openDetails(nav, id, type) } }
            composable("series") { CatalogScreen(app, movies = false) { id, type -> openDetails(nav, id, type) } }
            composable("search") { SearchScreen(app) { id, type -> openDetails(nav, id, type) } }
            composable("settings") { SettingsScreen(app, session) }
            composable(
                "movie/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                MovieDetailsScreen(app, id)
            }
        }
    }
}

private fun openDetails(nav: androidx.navigation.NavHostController, id: String, type: String) {
    if (type == "series") {
        // First slice: series opens via series details path later; use movie route for movies only.
        nav.navigate("movie/$id")
    } else {
        nav.navigate("movie/$id")
    }
}

@Composable
private fun HomeScreen(app: MediaMashApp, onOpenMovie: (String) -> Unit) {
    var data by remember { mutableStateOf<HomeResponse?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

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
                        home.hero?.let { if (it.type == "movie") onOpenMovie(it.id) }
                    }
                }
                items(home.sections) { section ->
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
                        items(section.items) { item ->
                            PosterCard(item) {
                                if (item.type == "movie") onOpenMovie(item.id)
                                else onOpenMovie(item.id)
                            }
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
            items(items.chunked(3)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { item ->
                        Box(modifier = Modifier.weight(1f)) {
                            PosterCard(item, modifier = Modifier.fillMaxWidth()) { onOpen(item.id, item.type) }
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
                    app.container.sessionRepository.setApiBaseUrl(url)
                    app.container.invalidateApi()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MmRed),
        ) { Text("Save server") }
        Spacer(Modifier.height(24.dp))
        Text("Signed in as ${session.users.find { it.id == session.activeUserId }?.name ?: "—"}", color = MmMuted)
        TextButton(onClick = { scope.launch { app.container.sessionRepository.selectProfile(null) } }) {
            Text("Switch profile", color = MmRed)
        }
    }
}

@Composable
private fun MovieDetailsScreen(app: MediaMashApp, id: String) {
    var details by remember { mutableStateOf<MovieDetails?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LaunchedEffect(id) {
        runCatching { app.container.catalogRepository.movie(id) }
            .onSuccess { details = it }
            .onFailure {
                // Series ids may land here from home rails — try series and show basic play via episode later.
                error = it.message
            }
    }

    when {
        details == null && error == null -> CenterLoading()
        details == null -> CenterMessage(error ?: "Not found")
        else -> {
            val d = details!!
            LazyColumn(modifier = Modifier.fillMaxSize().background(MmBlack)) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        AsyncImage(
                            model = d.backdrop ?: d.poster,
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
                        Text(d.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text(
                            listOfNotNull(d.year?.toString(), d.runtime?.let { "${it}m" }, d.rating?.let { "★ ${"%.1f".format(it)}" })
                                .joinToString(" · "),
                            color = MmMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                        Text(d.description.orEmpty(), color = Color.White, modifier = Modifier.padding(top = 12.dp))
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                context.startActivity(PlayerActivity.movieIntent(context, d.id, d.title))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MmRed),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Play")
                        }
                    }
                }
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
