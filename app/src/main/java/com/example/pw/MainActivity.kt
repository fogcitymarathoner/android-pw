package com.example.pw

import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.pw.ui.theme.PwTheme
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.database
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

const val FIREBASE_DB_URL = "https://fogcitymarathoner-default-rtdb.firebaseio.com"
val Firebase.realtimeDbRef get() = Firebase.database(FIREBASE_DB_URL).reference

class MainActivity : ComponentActivity() {
    private var keepScreenOnJob: Job? = null

    private val isRunningTest by lazy {
        try {
            Class.forName("androidx.test.espresso.Espresso")
            true
        } catch (e: Exception) {
            false
        }
    }

    fun keepScreenOnTemporarily(durationMs: Long = 30000) {
        if (isRunningTest) return
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        keepScreenOnJob?.cancel()
        keepScreenOnJob = lifecycleScope.launch {
            delay(durationMs)
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun onDestroy() {
        keepScreenOnJob?.cancel()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            Log.e("PW_AUTH", "MainActivity onCreate started")
            setContent {
                PwTheme {
                    val navController = rememberNavController()
                    val initialUser = remember { try { Firebase.auth.currentUser } catch(e: Exception) { null } }
                    var currentUserUid by remember { mutableStateOf(initialUser?.uid) }
                    var currentUserEmail by remember { mutableStateOf(initialUser?.email) }
                    var authStateResolved by remember { mutableStateOf(initialUser != null) }

                    DisposableEffect(Unit) {
                        val listener = FirebaseAuth.AuthStateListener { auth ->
                            val user = auth.currentUser
                            val authChanged = user?.uid != currentUserUid
                            val wasResolved = authStateResolved
                            currentUserUid = user?.uid
                            currentUserEmail = user?.email
                            authStateResolved = true

                            // The first Firebase result determines the graph's start route.
                            // Only navigate after that graph has been created.
                            if (authChanged && wasResolved) {
                                navController.navigate(if (user == null) "auth" else "passwords") {
                                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        Firebase.auth.addAuthStateListener(listener)
                        onDispose { Firebase.auth.removeAuthStateListener(listener) }
                    }

                    if (!authStateResolved) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = if (currentUserUid == null) "auth" else "passwords"
                        ) {
                            composable("auth") {
                                AuthScreen(onDebugLogin = { uid, email ->
                                    currentUserUid = uid
                                    currentUserEmail = email
                                    navController.navigate("passwords") {
                                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                })
                            }
                            composable("passwords") {
                                currentUserUid?.let { uid ->
                                    MainLayout(userId = uid, navController) {
                                        PasswordsScreen(userId = uid, userEmail = currentUserEmail ?: "", activity = this@MainActivity)
                                    }
                                }
                            }
                            composable("expenses") {
                                currentUserUid?.let { uid ->
                                    MainLayout(userId = uid, navController) {
                                        ExpensesScreen(userId = uid, userEmail = currentUserEmail ?: "")
                                    }
                                }
                            }
                            composable("subscriptions") {
                                currentUserUid?.let { uid ->
                                    MainLayout(userId = uid, navController) {
                                        SubscriptionsScreen(userId = uid, userEmail = currentUserEmail ?: "")
                                    }
                                }
                            }
                            composable("swim") {
                                currentUserUid?.let { uid ->
                                    var hideBottomBar by remember { mutableStateOf(false) }
                                    MainLayout(userId = uid, navController, hideBottomBar = hideBottomBar) {
                                        SwimScreen(
                                            userId = uid,
                                            userEmail = currentUserEmail ?: "",
                                            onFullScreenFormChange = { hideBottomBar = it }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("PW_AUTH", "FATAL CRASH in onCreate", e)
        }
    }
}

fun safeToast(context: android.content.Context, message: String, duration: Int = Toast.LENGTH_SHORT) {
    try {
        val looper = android.os.Looper.getMainLooper()
        if (looper != null) {
            android.os.Handler(looper).post {
                try {
                    Toast.makeText(context.applicationContext, message, duration).show()
                } catch (e: Exception) {
                    Log.e("PW", "Toast failed: ${e.message}")
                }
            }
        }
    } catch (e: Exception) {
        Log.e("PW", "safeToast failed: ${e.message}")
    }
}

@Composable
fun MainLayout(
    userId: String,
    navController: NavHostController,
    hideBottomBar: Boolean = false,
    content: @Composable () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            if (!hideBottomBar) NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Password, contentDescription = null) },
                    label = { Text("Passwords") },
                    selected = currentRoute == "passwords",
                    onClick = { navController.navigate("passwords") { launchSingleTop = true } },
                    modifier = Modifier.testTag("nav_passwords")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Receipt, contentDescription = null) },
                    label = { Text("Expenses") },
                    selected = currentRoute == "expenses",
                    onClick = { navController.navigate("expenses") { launchSingleTop = true } },
                    modifier = Modifier.testTag("nav_expenses")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Subscriptions, contentDescription = null) },
                    label = { Text("Subs") },
                    selected = currentRoute == "subscriptions",
                    onClick = { navController.navigate("subscriptions") { launchSingleTop = true } },
                    modifier = Modifier.testTag("nav_subs")
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Default.Pool, contentDescription = null) },
                    label = { Text("Swim") },
                    selected = currentRoute == "swim",
                    onClick = { navController.navigate("swim") { launchSingleTop = true } },
                    modifier = Modifier.testTag("nav_swim")
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            content()
        }
    }
}

@Composable
fun AuthScreen(onDebugLogin: (String, String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var statusText by remember { mutableStateOf("Ready to Sign In") }
    
    val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.ifBlank {
        "1007972461429-5crengcmsltgd0gs748urevthpi1clv6.apps.googleusercontent.com"
    }

    val googleSignInClient = remember {
        val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(
            com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(context, gso)
    }

    val legacySignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val task = com.google.android.gms.auth.api.signin.GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
                val idToken = account?.idToken
                if (idToken != null) {
                    statusText = "Firebase sign-in..."
                    scope.launch {
                        try {
                            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                            Firebase.auth.signInWithCredential(firebaseCredential).await()
                            statusText = "Success!"
                        } catch (e: Exception) {
                            statusText = "Firebase auth error: ${e.message}"
                        }
                    }
                } else {
                    statusText = "Failed to obtain ID token"
                }
            } catch (e: com.google.android.gms.common.api.ApiException) {
                statusText = "Google Sign-In failed (code ${e.statusCode}): ${e.message}"
            }
        } else {
            statusText = "Sign-In cancelled"
        }
    }

    fun launchLegacyGoogleSignIn() {
        statusText = "Launching Google Sign-In..."
        googleSignInClient.signOut().addOnCompleteListener {
            try {
                legacySignInLauncher.launch(googleSignInClient.signInIntent)
            } catch (e: Exception) {
                statusText = "Error launching Sign-In: ${e.message}"
            }
        }
    }

    val credentialManager = try {
        androidx.credentials.CredentialManager.create(context)
    } catch (e: Exception) {
        null
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "Personal Assistant", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = statusText, color = MaterialTheme.colorScheme.secondary)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = {
            Log.e("PW_AUTH", "Sign in with Google button clicked")
            statusText = "Sign-in button clicked..."
            safeToast(context, "Sign-in started...")
            
            if (credentialManager == null) {
                launchLegacyGoogleSignIn()
                return@Button
            }

            scope.launch {
                try {
                    val rawNonce = UUID.randomUUID().toString()
                    val bytes = rawNonce.toByteArray()
                    val md = java.security.MessageDigest.getInstance("SHA-256")
                    val digest = md.digest(bytes)
                    val hashedNonce = digest.fold("") { str, it -> str + "%02x".format(it) }

                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(webClientId)
                        .setNonce(hashedNonce)
                        .setAutoSelectEnabled(false) 
                        .build()

                    val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
                        .setNonce(hashedNonce)
                        .build()

                    statusText = "Requesting Auth..."
                    
                    val request = androidx.credentials.GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .addCredentialOption(signInWithGoogleOption)
                        .build()

                    val result = try {
                        credentialManager.getCredential(context as android.app.Activity, request)
                    } catch (e: androidx.credentials.exceptions.GetCredentialException) {
                        Log.e("PW_AUTH", "CredentialManager failed, trying GoogleSignInClient: ${e.message}")
                        statusText = "Falling back to Google Sign-In..."
                        launchLegacyGoogleSignIn()
                        return@launch
                    } catch (e: Exception) {
                        Log.e("PW_AUTH", "CredentialManager system error, trying GoogleSignInClient: ${e.message}")
                        launchLegacyGoogleSignIn()
                        return@launch
                    }

                    val credential = result.credential
                    statusText = "Processing credential..."

                    val googleIdTokenCredential = try {
                        if (credential is GoogleIdTokenCredential) {
                            credential
                        } else {
                            GoogleIdTokenCredential.createFrom(credential.data)
                        }
                    } catch (e: Exception) { 
                        null 
                    }

                    if (googleIdTokenCredential != null) {
                        statusText = "Firebase sign-in..."
                        val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                        Firebase.auth.signInWithCredential(firebaseCredential).await()
                        statusText = "Success!"
                    } else {
                        launchLegacyGoogleSignIn()
                    }
                } catch (e: Exception) {
                    launchLegacyGoogleSignIn()
                }
            }
        }) {
            Text("Sign in with Google")
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = {
                Log.d("PW_AUTH", "Debug Login clicked (Mock)")
                onDebugLogin("debug_user_123", "debug@example.com")
            },
            modifier = Modifier.testTag("debug_login")
        ) {
            Text("Debug Login (Anonymous)")
        }
    }
}

@Composable
fun PasswordsScreen(userId: String, userEmail: String, activity: MainActivity) {
    var passwords by remember { mutableStateOf(listOf<PwEntity>()) }
    var searchQuery by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var entryToEdit by remember { mutableStateOf<PwEntity?>(null) }
    var entryToDelete by remember { mutableStateOf<PwEntity?>(null) }
    var entryToView by remember { mutableStateOf<PwEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Detect if we are using the mock user for testing
    val isMockUser = userId.startsWith("debug_")

    if (!isMockUser) {
        val userKeys = remember(userId, userEmail) {
            val sanitized = userEmail.replace(".", "_").replace("#", "_").replace("$", "_").replace("[", "_").replace("]", "_")
            val prefix = userEmail.substringBefore("@")
            listOfNotNull(userId, sanitized, prefix).filter { it.isNotBlank() }.distinct()
        }

        DisposableEffect(userKeys) {
            val listeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()
            val pwMap = mutableMapOf<String, MutableMap<String, PwEntity>>()

            userKeys.forEach { key ->
                val refs = listOf(
                    Firebase.realtimeDbRef.child("users").child(key).child("passwords"),
                    Firebase.realtimeDbRef.child("passwords").child(key),
                    Firebase.realtimeDbRef.child("users").child(key)
                )

                refs.forEach { ref ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val mapForRef = mutableMapOf<String, PwEntity>()
                            val children = if (snapshot.hasChild("passwords")) snapshot.child("passwords").children else snapshot.children
                            children.forEach { child ->
                                val vendor = child.child("vendor").value?.toString()
                                    ?: child.child("name").value?.toString()
                                    ?: child.child("title").value?.toString()
                                    ?: child.child("site").value?.toString()
                                    ?: ""
                                val account = child.child("account").value?.toString()
                                    ?: child.child("username").value?.toString()
                                    ?: child.child("email").value?.toString()
                                    ?: child.child("user").value?.toString()
                                    ?: ""
                                val password = child.child("pw").value?.toString()
                                    ?: child.child("password").value?.toString()
                                    ?: child.child("pass").value?.toString()
                                    ?: ""
                                val memo = child.child("memo").value?.toString()
                                    ?: child.child("notes").value?.toString()
                                    ?: child.child("note").value?.toString()
                                    ?: ""

                                if (vendor.isNotBlank() || password.isNotBlank() || account.isNotBlank()) {
                                    val id = child.key ?: UUID.randomUUID().toString()
                                    mapForRef[id] = PwEntity(
                                        id = id,
                                        vendor = vendor,
                                        account = account,
                                        pw = password,
                                        memo = memo
                                    )
                                }
                            }
                            pwMap[ref.toString()] = mapForRef
                            passwords = pwMap.values.flatMap { it.values }.distinctBy { it.id }
                        }

                        override fun onCancelled(error: DatabaseError) {
                            Log.e("PW_SYNC", "Passwords listener cancelled: ${error.message}")
                        }
                    }
                    ref.addValueEventListener(listener)
                    listeners.add(ref to listener)
                }
            }

            onDispose { listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) } }
        }
    }

    val filtered = passwords.filter { 
        it.vendor.contains(searchQuery, ignoreCase = true) || it.account.contains(searchQuery, ignoreCase = true) 
    }

    if (showAddDialog) {
        EntryDialog(
            title = "Add Password",
            existingRecords = passwords,
            userEmail = userEmail,
            onDismiss = { showAddDialog = false },
            onSave = { v, a, p, m ->
                if (isMockUser) {
                    passwords = passwords + PwEntity(id = UUID.randomUUID().toString(), vendor = v, account = a, pw = p, memo = m)
                } else {
                    val newRef = Firebase.realtimeDbRef.child("users").child(userId).child("passwords").push()
                    val newKey = newRef.key ?: UUID.randomUUID().toString()
                    val newEntity = PwEntity(id = newKey, vendor = v, account = a, pw = p, memo = m)
                    newRef.setValue(newEntity)
                    Firebase.realtimeDbRef.child("passwords").child(userId).child(newKey).setValue(newEntity)
                }
                showAddDialog = false
            }
        )
    }

    entryToEdit?.let { entity ->
        EntryDialog(
            title = "Edit Password",
            initialVendor = entity.vendor,
            initialAccount = entity.account,
            initialPassword = entity.pw,
            initialMemo = entity.memo,
            existingRecords = passwords,
            userEmail = userEmail,
            onDismiss = { entryToEdit = null },
            onSave = { v, a, p, m ->
                if (isMockUser) {
                    passwords = passwords.map { if (it.id == entity.id) it.copy(vendor = v, account = a, pw = p, memo = m) else it }
                } else {
                    entity.id?.let { id ->
                        val updated = PwEntity(id = id, vendor = v, account = a, pw = p, memo = m)
                        Firebase.realtimeDbRef.child("users").child(userId).child("passwords").child(id).setValue(updated)
                        Firebase.realtimeDbRef.child("passwords").child(userId).child(id).setValue(updated)
                    }
                }
                entryToEdit = null
            }
        )
    }

    entryToDelete?.let { entity ->
        AlertDialog(onDismissRequest = { entryToDelete = null }, title = { Text("Delete Entry?") }, text = { Text("Delete ${entity.vendor}?") },
            confirmButton = { 
                Button(
                    onClick = { 
                        if (isMockUser) {
                            passwords = passwords.filter { it.id != entity.id }
                        } else {
                            entity.id?.let { id ->
                                Firebase.realtimeDbRef.child("users").child(userId).child("passwords").child(id).removeValue()
                            }
                        }
                        entryToDelete = null 
                    }, 
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete")
                ) { Text("Delete") } 
            },
            dismissButton = { TextButton(onClick = { entryToDelete = null }) { Text("Cancel") } }
        )
    }

    entryToView?.let { entity ->
        ViewPasswordDialog(entity = entity, onDismiss = { entryToView = null }, onCopy = {
            clipboardManager.setText(AnnotatedString(entity.pw))
            safeToast(context, "${entity.vendor}'s password copied")
            activity.keepScreenOnTemporarily()
        })
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true }, 
                containerColor = Color(0xFF2196F3), 
                contentColor = Color.White, 
                shape = CircleShape,
                modifier = Modifier.testTag("fab_add")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Password")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            TopHeader(userEmail, "My Passwords")
            SearchBar(searchQuery) { searchQuery = it }
            LazyColumn {
                items(filtered, key = { it.id ?: "" }) { item ->
                    PasswordCard(item, 
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(item.pw))
                            safeToast(context, "${item.vendor}'s password copied")
                            activity.keepScreenOnTemporarily()
                        },
                        onView = { entryToView = item },
                        onEdit = { entryToEdit = item },
                        onDelete = { entryToDelete = item }
                    )
                }
            }
        }
    }
}

@Composable
fun ExpensesScreen(userId: String, userEmail: String) {
    val context = LocalContext.current
    val db = remember { AppDatabase.getDatabase(context) }
    val expenseDao = remember { db.expenseDao() }
    val categoryDao = remember { db.categoryDao() }
    val vendorDao = remember { db.vendorDao() }
    
    val expensesWithDetails by expenseDao.getExpensesWithDetailsForUser(userId).collectAsState(initial = emptyList())
    val categories by categoryDao.getCategoriesForUser(userId).collectAsState(initial = emptyList())
    val vendors by vendorDao.getVendorsForUser(userId).collectAsState(initial = emptyList())
    
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedVendorId by remember { mutableStateOf<String?>(null) }
    var showBusinessVendors by remember { mutableStateOf(true) }
    
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf("list") }
    var selectedDateForModal by remember { mutableStateOf<Calendar?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showVendorManageDialog by remember { mutableStateOf(false) }
    var showCategoryManageDialog by remember { mutableStateOf(false) }
    var entryToEdit by remember { mutableStateOf<ExpenseWithDetails?>(null) }
    var entryToDelete by remember { mutableStateOf<Expense?>(null) }
    val scope = rememberCoroutineScope()

    // Detect if we are using the mock user for testing
    val isMockUser = userId.startsWith("debug_")

    val fbExpensesRef = remember(userId) { Firebase.realtimeDbRef.child("users").child(userId).child("expenses") }
    val fbCategoriesRef = remember(userId) { Firebase.realtimeDbRef.child("users").child(userId).child("categories") }
    val fbVendorsRef = remember(userId) { Firebase.realtimeDbRef.child("users").child(userId).child("vendors") }

    val userKeys = remember(userId, userEmail) {
        val sanitized = userEmail.replace(".", "_").replace("#", "_").replace("$", "_").replace("[", "_").replace("]", "_")
        val prefix = userEmail.substringBefore("@")
        listOfNotNull(userId, sanitized, prefix).filter { it.isNotBlank() }.distinct()
    }

    DisposableEffect(userKeys) {
        if (isMockUser) return@DisposableEffect onDispose {}

        val listeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()

        userKeys.forEach { key ->
            val refsCategories = listOf(
                Firebase.realtimeDbRef.child("users").child(key).child("categories"),
                Firebase.realtimeDbRef.child("categories").child(key)
            )
            val refsVendors = listOf(
                Firebase.realtimeDbRef.child("users").child(key).child("vendors"),
                Firebase.realtimeDbRef.child("vendors").child(key)
            )
            val refsExpenses = listOf(
                Firebase.realtimeDbRef.child("users").child(key).child("expenses"),
                Firebase.realtimeDbRef.child("expenses").child(key)
            )

            refsCategories.forEach { ref ->
                val catListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        scope.launch(Dispatchers.IO) {
                            val categoriesToSync = mutableListOf<Category>()
                            snapshot.children.forEach { child ->
                                val remoteId = child.key ?: return@forEach
                                val name = child.child("name").value?.toString() ?: ""
                                categoriesToSync.add(Category(remoteId = remoteId, name = name, userId = userId))
                            }
                            if (categoriesToSync.isNotEmpty()) categoryDao.insertAll(categoriesToSync)
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                ref.addValueEventListener(catListener)
                listeners.add(ref to catListener)
            }

            refsVendors.forEach { ref ->
                val vendorListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        scope.launch(Dispatchers.IO) {
                            val vendorsToSync = mutableListOf<Vendor>()
                            snapshot.children.forEach { child ->
                                val remoteId = child.key ?: return@forEach
                                val name = child.child("name").value?.toString() ?: ""
                                val rawBusiness = child.child("isBusiness").value ?: child.child("business").value
                                val isBusiness = when (rawBusiness) {
                                    is Boolean -> rawBusiness
                                    is Number -> rawBusiness.toInt() != 0
                                    is String -> rawBusiness.equals("true", ignoreCase = true) || rawBusiness == "1"
                                    else -> true
                                }
                                vendorsToSync.add(Vendor(remoteId = remoteId, name = name, userId = userId, isBusiness = isBusiness))
                            }
                            if (vendorsToSync.isNotEmpty()) vendorDao.insertAll(vendorsToSync)
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                ref.addValueEventListener(vendorListener)
                listeners.add(ref to vendorListener)
            }

            refsExpenses.forEach { ref ->
                val expListener = object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        scope.launch(Dispatchers.IO) {
                            val expensesToSync = mutableListOf<Expense>()
                            snapshot.children.forEach { child ->
                                val remoteId = child.key ?: return@forEach
                                val amount = child.child("amount").value?.toString() ?: ""
                                val date = child.child("date").value?.toString() ?: ""
                                val memo = child.child("memo").value?.toString() ?: ""
                                val remoteCatId = child.child("remoteCategoryId").value?.toString() ?: child.child("categoryId").value?.toString()
                                val remoteVendorId = child.child("remoteVendorId").value?.toString() ?: child.child("vendorId").value?.toString()
                                val rawRecorded = child.child("isRecorded").value ?: child.child("recorded").value
                                val isRecorded = when (rawRecorded) {
                                    is Boolean -> rawRecorded
                                    is Number -> rawRecorded.toInt() != 0
                                    is String -> rawRecorded.equals("true", ignoreCase = true) || rawRecorded == "1"
                                    else -> false
                                }

                                expensesToSync.add(Expense(
                                    remoteId = remoteId,
                                    vendorId = remoteVendorId,
                                    categoryId = remoteCatId,
                                    amount = amount,
                                    date = date,
                                    memo = memo,
                                    userId = userId,
                                    isRecorded = isRecorded
                                ))
                            }
                            if (expensesToSync.isNotEmpty()) expenseDao.insertAll(expensesToSync)
                        }
                    }
                    override fun onCancelled(error: DatabaseError) {}
                }
                ref.addValueEventListener(expListener)
                listeners.add(ref to expListener)
            }
        }

        onDispose {
            listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) }
        }
    }

    val onToggleExpenseRecorded: (Expense) -> Unit = { exp ->
        val updated = exp.copy(isRecorded = !exp.isRecorded)
        scope.launch {
            expenseDao.update(updated)
            if (!isMockUser) {
                updated.remoteId.let { rId ->
                    fbExpensesRef.child(rId).child("isRecorded").setValue(updated.isRecorded)
                }
            }
        }
    }

    val businessTypeByVendorId = remember(vendors) {
        vendors.associate { vendor -> vendor.remoteId to vendor.isBusiness }
    }

    val filtered = remember(
        expensesWithDetails,
        businessTypeByVendorId,
        selectedCategoryId,
        selectedVendorId,
        searchQuery,
        showBusinessVendors
    ) {
        expensesWithDetails.filter { 
            (selectedCategoryId == null || it.expense.categoryId == selectedCategoryId) &&
            (selectedVendorId == null || it.expense.vendorId == selectedVendorId) &&
            (it.expense.vendorId?.let { vendorId -> businessTypeByVendorId[vendorId] } == showBusinessVendors) &&
            (searchQuery.isBlank() || 
             (it.vendorName ?: "").contains(searchQuery, ignoreCase = true) || 
             (it.categoryName ?: "").contains(searchQuery, ignoreCase = true))
        }.sortedByDescending { it.expense.date }
    }

    // Vendors filtered by selected category for the workflow
    val vendorsForCategory = remember(vendors, selectedCategoryId, expensesWithDetails) {
        val list = if (selectedCategoryId == null) vendors
        else {
            val vendorIdsInCategory = expensesWithDetails
                .filter { it.expense.categoryId == selectedCategoryId }
                .mapNotNull { it.expense.vendorId }
                .toSet()
            vendors.filter { it.remoteId in vendorIdsInCategory }
        }
        list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    val sortedCategories = remember(categories) {
        categories.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    if (showAddDialog) {
        ExpenseDialog(
            initialVendorId = selectedVendorId,
            initialCategoryId = selectedCategoryId,
            categories = categories,
            vendors = vendors,
            onDismiss = { showAddDialog = false },
            onSave = { vendorId, catId, a, d, m, isRec ->
                scope.launch {
                    val cat = categories.find { it.remoteId == catId }
                    val ven = vendors.find { it.remoteId == vendorId }
                    
                    val remoteId = if (isMockUser) UUID.randomUUID().toString() else fbExpensesRef.push().key ?: ""
                    
                    val expense = Expense(
                        remoteId = remoteId,
                        vendorId = vendorId, 
                        categoryId = catId, 
                        amount = a, 
                        date = d, 
                        memo = m, 
                        userId = userId,
                        isRecorded = isRec
                    )
                    expenseDao.insert(expense)
                    
                    if (!isMockUser) {
                        Firebase.realtimeDbRef.child("users").child(userId).child("expenses").child(remoteId).setValue(mapOf(
                            "amount" to a,
                            "date" to d,
                            "memo" to m,
                            "remoteCategoryId" to cat?.remoteId,
                            "remoteVendorId" to ven?.remoteId,
                            "isRecorded" to isRec
                        ))
                    }
                }
                showAddDialog = false
            },
            onAddCategory = { name ->
                scope.launch {
                    val rid = if (isMockUser) UUID.randomUUID().toString() else fbCategoriesRef.push().key ?: ""
                    categoryDao.insert(Category(remoteId = rid, name = name, userId = userId))
                    if (!isMockUser) fbCategoriesRef.child(rid).setValue(mapOf("name" to name))
                }
            },
            onAddVendor = { name, isBusiness ->
                scope.launch {
                    val rid = if (isMockUser) UUID.randomUUID().toString() else fbVendorsRef.push().key ?: ""
                    val newVendor = Vendor(remoteId = rid, name = name, userId = userId, isBusiness = isBusiness)
                    vendorDao.insert(newVendor)
                    if (!isMockUser) fbVendorsRef.child(rid).setValue(mapOf("name" to name, "isBusiness" to isBusiness, "business" to isBusiness))
                }
            },
            onManageCategories = { showCategoryManageDialog = true },
            onManageVendors = { showVendorManageDialog = true }
        )
    }

    if (showVendorManageDialog) {
        ManageVendorsDialog(
            vendors = vendors,
            onDismiss = { showVendorManageDialog = false },
            onDelete = { id ->
                scope.launch {
                    val count = expenseDao.getExpenseCountForVendor(id)
                    if (count > 0) {
                        safeToast(context, "Cannot delete: $count expenses linked to this vendor", Toast.LENGTH_LONG)
                    } else {
                        val vendor = vendors.find { it.remoteId == id }
                        vendor?.let {
                            vendorDao.delete(it)
                            if (!isMockUser) fbVendorsRef.child(id).removeValue()
                        }
                    }
                }
            },
            onSaveVendor = { id, name, isBusiness ->
                scope.launch {
                    val rid = id ?: (if (isMockUser) UUID.randomUUID().toString() else fbVendorsRef.push().key ?: "")
                    val updatedVendor = Vendor(remoteId = rid, name = name, userId = userId, isBusiness = isBusiness)
                    vendorDao.insert(updatedVendor)
                    if (!isMockUser) fbVendorsRef.child(rid).setValue(mapOf("name" to name, "isBusiness" to isBusiness, "business" to isBusiness))
                }
            }
        )
    }

    if (showCategoryManageDialog) {
        ManageItemsDialog(
            title = "Manage Categories",
            items = categories.map { it.remoteId to it.name },
            onDismiss = { showCategoryManageDialog = false },
            onDelete = { id ->
                scope.launch {
                    val count = expenseDao.getExpenseCountForCategory(id)
                    if (count > 0) {
                        safeToast(context, "Cannot delete: $count expenses linked to this category", Toast.LENGTH_LONG)
                    } else {
                        val category = categories.find { it.remoteId == id }
                        category?.let {
                            categoryDao.delete(it)
                            if (!isMockUser) fbCategoriesRef.child(id).removeValue()
                        }
                    }
                }
            },
            onRename = { id, newName ->
                scope.launch {
                    val category = categories.find { it.remoteId == id }
                    category?.let {
                        val updated = it.copy(name = newName)
                        categoryDao.insert(updated)
                        if (!isMockUser) fbCategoriesRef.child(id).child("name").setValue(newName)
                    }
                }
            },
            onAdd = { name ->
                scope.launch {
                    val rid = if (isMockUser) UUID.randomUUID().toString() else fbCategoriesRef.push().key ?: ""
                    categoryDao.insert(Category(remoteId = rid, name = name, userId = userId))
                    if (!isMockUser) fbCategoriesRef.child(rid).setValue(mapOf("name" to name))
                }
            }
        )
    }

    entryToEdit?.let { item ->
        ExpenseDialog(
            initialVendorId = item.expense.vendorId,
            initialCategoryId = item.expense.categoryId,
            initialAmount = item.expense.amount,
            initialDate = item.expense.date,
            initialMemo = item.expense.memo,
            initialIsRecorded = item.expense.isRecorded,
            categories = categories,
            vendors = vendors,
            onDismiss = { entryToEdit = null },
            onSave = { venId, catId, a, d, m, isRec ->
                scope.launch {
                    val cat = categories.find { it.remoteId == catId }
                    val ven = vendors.find { it.remoteId == venId }
                    val updatedExpense = item.expense.copy(vendorId = venId, categoryId = catId, amount = a, date = d, memo = m, isRecorded = isRec)
                    expenseDao.update(updatedExpense)
                    
                    updatedExpense.remoteId?.let { rId ->
                        fbExpensesRef.child(rId).setValue(mapOf(
                            "amount" to a,
                            "date" to d,
                            "memo" to m,
                            "remoteCategoryId" to cat?.remoteId,
                            "remoteVendorId" to ven?.remoteId,
                            "isRecorded" to isRec
                        ))
                    }
                }
                entryToEdit = null
            },
            onAddCategory = { name ->
                scope.launch {
                    val newCatRef = fbCategoriesRef.push()
                    val rid = newCatRef.key!!
                    categoryDao.insert(Category(remoteId = rid, name = name, userId = userId))
                    newCatRef.setValue(mapOf("name" to name))
                }
            },
            onAddVendor = { name, isBusiness ->
                scope.launch {
                    val rid = if (isMockUser) UUID.randomUUID().toString() else fbVendorsRef.push().key ?: ""
                    val newVendor = Vendor(remoteId = rid, name = name, userId = userId, isBusiness = isBusiness)
                    vendorDao.insert(newVendor)
                    if (!isMockUser) fbVendorsRef.child(rid).setValue(mapOf("name" to name, "isBusiness" to isBusiness, "business" to isBusiness))
                }
            },
            onManageCategories = { showCategoryManageDialog = true },
            onManageVendors = { showVendorManageDialog = true }
        )
    }

    entryToDelete?.let { item ->
        AlertDialog(onDismissRequest = { entryToDelete = null }, title = { Text("Delete Expense?") }, text = { Text("Delete expense for ${item.vendorId ?: "item"}?") },
            confirmButton = { 
                Button(
                    onClick = { 
                        scope.launch { 
                            expenseDao.delete(item) 
                            if (!isMockUser) item.remoteId?.let { fbExpensesRef.child(it).removeValue() }
                        }
                        entryToDelete = null 
                    }, 
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_exp")
                ) { Text("Delete") } 
            },
            dismissButton = { TextButton(onClick = { entryToDelete = null }) { Text("Cancel") } }
        )
    }

    selectedDateForModal?.let { date ->
        val dayExps = remember(filtered, date) { getExpensesForDate(filtered, date) }

        DateExpensesModal(
            date = date,
            expenses = dayExps,
            onEditItem = { 
                selectedDateForModal = null
                entryToEdit = it 
            },
            onDeleteItem = { 
                selectedDateForModal = null
                entryToDelete = it 
            },
            onToggleRecorded = onToggleExpenseRecorded,
            onDismiss = { selectedDateForModal = null }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true }, 
                containerColor = Color(0xFF4CAF50), 
                contentColor = Color.White, 
                shape = CircleShape,
                modifier = Modifier.testTag("fab_add_expense")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Expense")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            // HIGH-LEVEL HEADER (Compact)
            Surface(tonalElevation = 2.dp) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    TopHeader(userEmail, "Expenses")
                    // SEARCH BAR (Takes up one full width line)
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search...") },
                        leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                        trailingIcon = { if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) { Icon(Icons.Default.Clear, null) } },
                        singleLine = true,
                        shape = CircleShape,
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.Transparent)
                    )
                }
            }

            // Control Bar: Personal/Business Switch on Left, List/Calendar View Mode Toggle on Right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showBusinessVendors) "Business Expenses" else "Personal Expenses",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = showBusinessVendors,
                        onCheckedChange = { showBusinessVendors = it },
                        modifier = Modifier.testTag("switch_vendor_type")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewMode = "list" }, 
                        modifier = Modifier
                            .background(if (viewMode == "list") MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
                            .testTag("btn_exp_view_list")
                    ) {
                        Icon(Icons.Default.List, contentDescription = "List View")
                    }
                    IconButton(
                        onClick = { viewMode = "calendar" },
                        modifier = Modifier
                            .background(if (viewMode == "calendar") MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
                            .testTag("btn_exp_view_calendar")
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = "Calendar View")
                    }
                }
            }

            // FILTER ROW (Logic-based placement: Horizontal chips)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Category Filter Chip
                var catExpanded by remember { mutableStateOf(false) }
                val currentCat = categories.find { it.remoteId == selectedCategoryId }
                Box {
                    FilterChip(
                        selected = selectedCategoryId != null,
                        onClick = { catExpanded = true },
                        label = { Text(currentCat?.name ?: "Category") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        modifier = Modifier.testTag("chip_category")
                    )
                    DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("All Categories") }, 
                            onClick = { 
                                selectedCategoryId = null
                                selectedVendorId = null 
                                catExpanded = false 
                            },
                            modifier = Modifier.testTag("filter_cat_all")
                        )
                        sortedCategories.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.name) }, 
                                onClick = { 
                                    selectedCategoryId = c.remoteId
                                    selectedVendorId = null // Clear vendor when category changes as requested
                                    catExpanded = false 
                                },
                                modifier = Modifier.testTag("filter_cat_${c.name}")
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Manage Categories...", color = MaterialTheme.colorScheme.primary) },
                            onClick = { catExpanded = false; showCategoryManageDialog = true },
                            modifier = Modifier.testTag("filter_cat_manage")
                        )
                    }
                }

                // Vendor Filter Chip
                var venExpanded by remember { mutableStateOf(false) }
                val currentVen = vendors.find { it.remoteId == selectedVendorId }
                Box {
                    FilterChip(
                        selected = selectedVendorId != null,
                        onClick = { venExpanded = true },
                        label = { Text(currentVen?.name ?: "Vendor") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        enabled = true,
                        modifier = Modifier.testTag("chip_vendor")
                    )
                    DropdownMenu(expanded = venExpanded, onDismissRequest = { venExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("All Vendors") }, 
                            onClick = { selectedVendorId = null; venExpanded = false },
                            modifier = Modifier.testTag("filter_ven_all")
                        )
                        vendorsForCategory.forEach { v ->
                            DropdownMenuItem(
                                text = { Text(if (v.isBusiness) "${v.name} (Business)" else v.name) }, 
                                onClick = { selectedVendorId = v.remoteId; venExpanded = false },
                                modifier = Modifier.testTag("filter_ven_${v.name}")
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Manage Vendors...", color = MaterialTheme.colorScheme.primary) },
                            onClick = { venExpanded = false; showVendorManageDialog = true },
                            modifier = Modifier.testTag("filter_ven_manage")
                        )
                    }
                }
            }

            // RESULTS AREA (List or Calendar)
            if (viewMode == "list") {
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No matching expenses", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 80.dp) // Space for FAB
                    ) {
                        items(filtered, key = { it.expense.remoteId }) { item ->
                            ExpenseCard(
                                item = item, 
                                onEdit = { entryToEdit = item }, 
                                onDelete = { entryToDelete = item.expense },
                                onToggleRecorded = { exp -> onToggleExpenseRecorded(exp) }
                            )
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    ExpenseCalendarView(
                        expensesWithDetails = filtered,
                        onViewItem = { entryToEdit = it },
                        onSelectDate = { selectedDateForModal = it },
                        onToggleRecorded = onToggleExpenseRecorded
                    )
                }
            }
        }
    }
}

@Composable
fun SubscriptionsScreen(userId: String, userEmail: String) {
    var subscriptions by remember { mutableStateOf(listOf<Subscription>()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPeriodFilter by remember { mutableStateOf("all") }
    var viewMode by remember { mutableStateOf("list") } // "list" or "calendar"
    var showActiveFilter by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var entryToEdit by remember { mutableStateOf<Subscription?>(null) }
    var entryToDelete by remember { mutableStateOf<Subscription?>(null) }
    var entryToView by remember { mutableStateOf<Subscription?>(null) }
    val scope = rememberCoroutineScope()

    // Detect if we are using the mock user for testing
    val isMockUser = userId.startsWith("debug_")

    if (!isMockUser) {
        val userKeys = remember(userId, userEmail) {
            val sanitized = userEmail.replace(".", "_").replace("#", "_").replace("$", "_").replace("[", "_").replace("]", "_")
            val prefix = userEmail.substringBefore("@")
            listOfNotNull(userId, sanitized, prefix).filter { it.isNotBlank() }.distinct()
        }

        DisposableEffect(userKeys) {
            val listeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()
            val subMap = mutableMapOf<String, MutableMap<String, Subscription>>()

            userKeys.forEach { key ->
                val refs = listOf(
                    Firebase.realtimeDbRef.child("users").child(key).child("subscriptions"),
                    Firebase.realtimeDbRef.child("subscriptions").child(key),
                    Firebase.realtimeDbRef.child("users").child(key),
                    Firebase.realtimeDbRef.child("subscriptions")
                )

                refs.forEach { ref ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val pathKey = ref.toString()
                            val pathMap = mutableMapOf<String, Subscription>()
                            for (child in snapshot.children) {
                                val name = child.child("name").value?.toString() 
                                    ?: child.child("title").value?.toString() 
                                    ?: child.child("service").value?.toString() 
                                    ?: child.child("vendor").value?.toString() 
                                    ?: ""
                                val account = child.child("account").value?.toString() 
                                    ?: child.child("username").value?.toString() 
                                    ?: child.child("email").value?.toString() 
                                    ?: ""
                                val amount = child.child("amount").value?.toString() 
                                    ?: child.child("price").value?.toString() 
                                    ?: child.child("cost").value?.toString() 
                                    ?: ""
                                val dueDate = child.child("dueDate").value?.toString() 
                                    ?: child.child("date").value?.toString() 
                                    ?: child.child("due").value?.toString() 
                                    ?: ""
                                val period = child.child("period").value?.toString() 
                                    ?: child.child("frequency").value?.toString() 
                                    ?: child.child("recurrence").value?.toString() 
                                    ?: "monthly"
                                val month = child.child("month").value?.toString() ?: ""
                                val calendarDate = child.child("calendarDate").value?.toString() ?: ""
                                val memo = child.child("memo").value?.toString() 
                                    ?: child.child("notes").value?.toString() 
                                    ?: ""
                                val rawActive = child.child("isActive").value ?: child.child("active").value
                                val isActive = when (rawActive) {
                                    is Boolean -> rawActive
                                    is Number -> rawActive.toInt() != 0
                                    is String -> rawActive.equals("true", ignoreCase = true) || rawActive == "1"
                                    else -> true
                                }
                                val rawRecorded = child.child("isRecorded").value ?: child.child("recorded").value
                                val isRecorded = when (rawRecorded) {
                                    is Boolean -> rawRecorded
                                    is Number -> rawRecorded.toInt() != 0
                                    is String -> rawRecorded.equals("true", ignoreCase = true) || rawRecorded == "1"
                                    else -> false
                                }

                                if (name.isNotBlank() || dueDate.isNotBlank() || amount.isNotBlank()) {
                                    val childKey = child.key ?: UUID.randomUUID().toString()
                                    pathMap[childKey] = Subscription(
                                        id = childKey, name = name, account = account, amount = amount,
                                        dueDate = dueDate, period = period, month = month, calendarDate = calendarDate,
                                        memo = memo, isActive = isActive, isRecorded = isRecorded
                                    )
                                }
                            }
                            subMap[pathKey] = pathMap
                            val mergedList = subMap.values.flatMap { it.values }.distinctBy { it.id }
                            scope.launch(Dispatchers.Main) {
                                subscriptions = mergedList
                            }
                        }
                        override fun onCancelled(error: DatabaseError) {
                            Log.e("PW_SYNC", "Subscriptions listener cancelled: ${error.message}")
                        }
                    }
                    ref.addValueEventListener(listener)
                    listeners.add(ref to listener)
                }
            }

            onDispose {
                listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) }
            }
        }
    }

    var selectedDateForModal by remember { mutableStateOf<Calendar?>(null) }

    val onToggleRecorded: (Subscription) -> Unit = { sub ->
        val updated = sub.copy(isRecorded = !sub.isRecorded)
        if (isMockUser) {
            subscriptions = subscriptions.map { if (it.id == sub.id) updated else it }
        } else {
            sub.id?.let { id ->
                Firebase.realtimeDbRef.child("users").child(userId).child("subscriptions").child(id).setValue(updated)
            }
        }
    }

    val filtered = remember(subscriptions, searchQuery, selectedPeriodFilter, showActiveFilter) {
        subscriptions
            .filter { 
                (it.name.contains(searchQuery, ignoreCase = true) || it.account.contains(searchQuery, ignoreCase = true)) &&
                (selectedPeriodFilter == "all" || it.period.lowercase().replace("_", " ") == selectedPeriodFilter) &&
                (it.isActive == showActiveFilter)
            }
            .sortByDueDate()
    }

    if (showAddDialog) {
        SubscriptionDialog(onDismiss = { showAddDialog = false }, onSave = { n, a, am, d, p, mth, cd, m, active, recorded ->
            val newSub = Subscription(id = UUID.randomUUID().toString(), name = n, account = a, amount = am, dueDate = d, period = p, month = mth, calendarDate = cd, memo = m, isActive = active, isRecorded = recorded)
            if (isMockUser) {
                subscriptions = subscriptions + newSub
            } else {
                Firebase.realtimeDbRef.child("users").child(userId).child("subscriptions").push().setValue(newSub)
            }
            showAddDialog = false
        })
    }

    entryToEdit?.let { item ->
        SubscriptionDialog(
            initialName = item.name, 
            initialAccount = item.account, 
            initialAmount = item.amount, 
            initialDueDate = item.dueDate, 
            initialPeriod = item.period,
            initialMonth = item.month,
            initialCalendarDate = item.calendarDate,
            initialMemo = item.memo,
            initialIsActive = item.isActive,
            initialIsRecorded = item.isRecorded,
            onDismiss = { entryToEdit = null }, 
            onSave = { n, a, am, d, p, mth, cd, m, active, recorded ->
                val updatedSub = Subscription(id = item.id, name = n, account = a, amount = am, dueDate = d, period = p, month = mth, calendarDate = cd, memo = m, isActive = active, isRecorded = recorded)
                if (isMockUser) {
                    subscriptions = subscriptions.map { if (it.id == item.id) updatedSub else it }
                } else {
                    item.id?.let { id ->
                        Firebase.realtimeDbRef.child("users").child(userId).child("subscriptions").child(id).setValue(updatedSub)
                    }
                }
                entryToEdit = null
            }
        )
    }

    entryToDelete?.let { item ->
        AlertDialog(onDismissRequest = { entryToDelete = null }, title = { Text("Delete Subscription?") }, text = { Text("Delete ${item.name}?") },
            confirmButton = { 
                Button(
                    onClick = { 
                        if (isMockUser) {
                            subscriptions = subscriptions.filter { it.id != item.id }
                        } else {
                            item.id?.let { id ->
                                Firebase.realtimeDbRef.child("users").child(userId).child("subscriptions").child(id).removeValue()
                            }
                        }
                        entryToDelete = null 
                    }, 
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_sub")
                ) { Text("Delete") } 
            },
            dismissButton = { TextButton(onClick = { entryToDelete = null }) { Text("Cancel") } }
        )
    }

    entryToView?.let { item ->
        ViewSubscriptionDialog(
            item = item,
            onDismiss = { entryToView = null }
        )
    }

    selectedDateForModal?.let { date ->
        val daySubs = getSubscriptionsForDate(filtered, date)

        DateSubscriptionsModal(
            date = date,
            subscriptions = daySubs,
            onViewItem = { 
                selectedDateForModal = null
                entryToView = it 
            },
            onEditItem = { 
                selectedDateForModal = null
                entryToEdit = it 
            },
            onDeleteItem = { 
                selectedDateForModal = null
                entryToDelete = it 
            },
            onToggleRecorded = onToggleRecorded,
            onDismiss = { selectedDateForModal = null }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true }, 
                containerColor = Color(0xFFFF9800), 
                contentColor = Color.White, 
                shape = CircleShape,
                modifier = Modifier.testTag("fab_add_sub")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Subscription")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Subscriptions v2.1", 
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.testTag("header_subscriptions")
                )
                TextButton(onClick = { Firebase.auth.signOut() }) { Text("Sign Out") }
            }
            Text(text = "Logged in as: $userEmail", style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(16.dp))

            if (viewMode == "list") {
                SearchBar(searchQuery) { searchQuery = it }
                
                // Duration Filter Chips (Full width row)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "all" to "All",
                        "monthly" to "Monthly",
                        "every two months" to "2 Months",
                        "annual" to "Annual"
                    ).forEach { (p, labelText) ->
                        FilterChip(
                            selected = selectedPeriodFilter == p,
                            onClick = { selectedPeriodFilter = p },
                            label = { Text(labelText) },
                            modifier = Modifier.testTag("filter_sub_${p.replace(" ", "_")}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            // Control Bar: Active Toggle on Left, List/Calendar View Mode Toggle on Right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (showActiveFilter) "Showing Active" else "Showing Inactive", 
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = showActiveFilter,
                        onCheckedChange = { showActiveFilter = it },
                        modifier = Modifier.testTag("switch_filter_active")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewMode = "list" }, 
                        modifier = Modifier
                            .background(if (viewMode == "list") MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
                            .testTag("btn_view_list")
                    ) {
                        Icon(Icons.Default.List, contentDescription = "List View")
                    }
                    IconButton(
                        onClick = { viewMode = "calendar" },
                        modifier = Modifier
                            .background(if (viewMode == "calendar") MaterialTheme.colorScheme.primaryContainer else Color.Transparent, CircleShape)
                            .testTag("btn_view_calendar")
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = "Calendar View")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            if (viewMode == "list") {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filtered, key = { it.id ?: "${it.name}_${it.dueDate}_${it.amount}" }) { item ->
                        SubscriptionCard(
                            item = item, 
                            onView = { entryToView = item },
                            onEdit = { entryToEdit = item }, 
                            onDelete = { entryToDelete = item },
                            onToggleRecorded = onToggleRecorded
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.weight(1f)) {
                    SubscriptionCalendarView(
                        subscriptions = filtered,
                        onViewItem = { entryToView = it },
                        onSelectDate = { selectedDateForModal = it },
                        onToggleRecorded = onToggleRecorded
                    )
                }
            }
        }
    }
}

fun getSubscriptionsForDate(subscriptions: List<Subscription>, date: Calendar): List<Subscription> {
    val day = date.get(Calendar.DAY_OF_MONTH)
    val monthIdx = date.get(Calendar.MONTH)
    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    return subscriptions.filter { sub ->
        val dueDay = Regex("(\\d+)").find(sub.dueDate)?.value?.toIntOrNull() ?: -1
        if (dueDay != day) return@filter false
        
        val periodLower = sub.period.lowercase().replace("_", " ")
        if (periodLower == "annual") {
            val subMonth = months.indexOfFirst { it.equals(sub.dueDate.split(" ").firstOrNull(), ignoreCase = true) }.takeIf { it != -1 } ?: -1
            subMonth == monthIdx
        } else if (periodLower == "every two months") {
            val startMonthName = sub.dueDate.split(" ").firstOrNull() ?: sub.month
            val startMonthIndex = months.indexOfFirst { it.equals(startMonthName, ignoreCase = true) }.takeIf { it != -1 } ?: -1
            if (startMonthIndex != -1) {
                val monthDiff = (monthIdx - startMonthIndex + 12) % 12
                monthDiff % 2 == 0
            } else {
                true
            }
        } else {
            true
        }
    }
}

@Composable
fun DateSubscriptionsModal(
    date: Calendar,
    subscriptions: List<Subscription>,
    onViewItem: (Subscription) -> Unit,
    onEditItem: (Subscription) -> Unit,
    onDeleteItem: (Subscription) -> Unit,
    onToggleRecorded: (Subscription) -> Unit = {},
    onDismiss: () -> Unit
) {
    val currentLocale = remember { Locale.getDefault() }
    val dateText = SimpleDateFormat("EEEE, MMMM d, yyyy", currentLocale).format(date.time)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.testTag("dialog_date_subs_title")
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            ) {
                if (subscriptions.isEmpty()) {
                    Text("No subscriptions due on this date.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    subscriptions.forEach { item ->
                        SubscriptionCard(
                            item = item,
                            onView = { onViewItem(item) },
                            onEdit = { onEditItem(item) },
                            onDelete = { onDeleteItem(item) },
                            onToggleRecorded = onToggleRecorded
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_date_subs_modal")
            ) { Text("Close") }
        }
    )
}

@Composable
fun SubscriptionCalendarView(
    subscriptions: List<Subscription>, 
    onViewItem: (Subscription) -> Unit,
    onSelectDate: (Calendar) -> Unit,
    onToggleRecorded: (Subscription) -> Unit = {}
) {
    var calendarState by remember { mutableStateOf(Calendar.getInstance()) }
    var calendarMode by remember { mutableStateOf("month") } // "month", "week", "day"
    val currentLocale = remember { Locale.getDefault() }

    val currentMonth = calendarState.get(Calendar.MONTH)
    val months = remember { listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December") }

    fun getSubscriptionsForDate(date: Calendar): List<Subscription> {
        val day = date.get(Calendar.DAY_OF_MONTH)
        val monthIdx = date.get(Calendar.MONTH)
        return subscriptions.filter { sub ->
            val dueDay = Regex("(\\d+)").find(sub.dueDate)?.value?.toIntOrNull() ?: -1
            if (dueDay != day) return@filter false
            
            val periodLower = sub.period.lowercase().replace("_", " ")
            if (periodLower == "annual") {
                val subMonth = months.indexOfFirst { it.equals(sub.dueDate.split(" ").firstOrNull(), ignoreCase = true) }.takeIf { it != -1 } ?: -1
                subMonth == monthIdx
            } else if (periodLower == "every two months") {
                val startMonthName = sub.dueDate.split(" ").firstOrNull() ?: sub.month
                val startMonthIndex = months.indexOfFirst { it.equals(startMonthName, ignoreCase = true) }.takeIf { it != -1 } ?: -1
                if (startMonthIndex != -1) {
                    val monthDiff = (monthIdx - startMonthIndex + 12) % 12
                    monthDiff % 2 == 0
                } else {
                    true
                }
            } else {
                true
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(vertical = 8.dp)) {
        // Mode Selector: Month | Week | Day
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            listOf("month" to "Month", "week" to "Week", "day" to "Day").forEach { (mode, label) ->
                FilterChip(
                    selected = calendarMode == mode,
                    onClick = { calendarMode = mode },
                    label = { Text(label) },
                    modifier = Modifier.padding(horizontal = 4.dp).testTag("btn_cal_mode_$mode")
                )
            }
        }

        // Navigation Header
        Surface(
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp), 
                horizontalArrangement = Arrangement.SpaceBetween, 
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val newCal = calendarState.clone() as Calendar
                    when (calendarMode) {
                        "month" -> newCal.add(Calendar.MONTH, -1)
                        "week" -> newCal.add(Calendar.WEEK_OF_YEAR, -1)
                        "day" -> newCal.add(Calendar.DAY_OF_YEAR, -1)
                    }
                    calendarState = newCal
                }) { Icon(Icons.Default.ChevronLeft, "Prev") }
                
                val titleText = when (calendarMode) {
                    "month" -> SimpleDateFormat("MMMM yyyy", currentLocale).format(calendarState.time)
                    "week" -> {
                        val weekStart = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
                        val weekEnd = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SATURDAY) }
                        "${SimpleDateFormat("MMM d", currentLocale).format(weekStart.time)} - ${SimpleDateFormat("MMM d, yyyy", currentLocale).format(weekEnd.time)}"
                    }
                    else -> SimpleDateFormat("EEEE, MMM d, yyyy", currentLocale).format(calendarState.time)
                }

                Text(
                    text = titleText, 
                    style = MaterialTheme.typography.titleMedium, 
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("text_cal_header_title")
                )
                
                IconButton(onClick = {
                    val newCal = calendarState.clone() as Calendar
                    when (calendarMode) {
                        "month" -> newCal.add(Calendar.MONTH, 1)
                        "week" -> newCal.add(Calendar.WEEK_OF_YEAR, 1)
                        "day" -> newCal.add(Calendar.DAY_OF_YEAR, 1)
                    }
                    calendarState = newCal
                }) { Icon(Icons.Default.ChevronRight, "Next") }
            }
        }

        when (calendarMode) {
            "month" -> {
                // Days of Week Header
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                    listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                        Text(
                            text = it, 
                            modifier = Modifier.weight(1f), 
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                val daysInMonth = calendarState.getActualMaximum(Calendar.DAY_OF_MONTH)
                val firstDayOfMonth = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                val firstDayOfWeek = firstDayOfMonth.get(Calendar.DAY_OF_WEEK)
                
                val days = remember(calendarState) {
                    val list = mutableListOf<Int?>()
                    repeat(firstDayOfWeek - 1) { list.add(null) }
                    for (i in 1..daysInMonth) { list.add(i) }
                    while (list.size % 7 != 0) { list.add(null) }
                    list
                }

                val daySubsMap = remember(subscriptions, currentMonth) {
                    val map = mutableMapOf<Int, List<Subscription>>()
                    for (day in 1..31) {
                        val testCal = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                        val filteredForDay = getSubscriptionsForDate(testCal)
                        if (filteredForDay.isNotEmpty()) map[day] = filteredForDay
                    }
                    map
                }

                val rows = days.chunked(7)
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    rows.forEach { rowDays ->
                        Row(modifier = Modifier.fillMaxWidth().height(75.dp)) {
                            rowDays.forEach { day ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(75.dp)
                                        .border(0.2.dp, Color.LightGray)
                                        .background(if (day != null && isToday(day, calendarState)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f) else Color.Transparent)
                                        .then(if (day != null) Modifier.clickable {
                                            val targetCal = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                                            onSelectDate(targetCal)
                                        } else Modifier)
                                        .padding(2.dp)
                                ) {
                                    if (day != null) {
                                        val isCurrentDay = isToday(day, calendarState)
                                        val daySubs = daySubsMap[day] ?: emptyList()

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = day.toString(), 
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isCurrentDay) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCurrentDay) Color.Black else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(2.dp)
                                            )
                                            if (daySubs.size > 2) {
                                                Text(
                                                    text = "+${daySubs.size - 2}", 
                                                    style = MaterialTheme.typography.labelSmall, 
                                                    fontSize = 8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(end = 2.dp)
                                                )
                                            }
                                        }

                                        daySubs.take(2).forEach { sub ->
                                            val isRed = sub.isRecorded
                                            Surface(
                                                color = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(2.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 1.dp)
                                                    .clickable { onViewItem(sub) }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = sub.name, 
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        fontSize = 8.sp,
                                                        color = if (isRed) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = { onToggleRecorded(sub) },
                                                        modifier = Modifier.size(12.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isRed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                            contentDescription = "Toggle Recorded",
                                                            tint = if (isRed) Color.White else MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "week" -> {
                val weekStart = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY) }
                val weekDays = remember(calendarState) {
                    (0..6).map { i ->
                        (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                    }
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    weekDays.forEach { date ->
                        val daySubs = getSubscriptionsForDate(date)
                        val isSelectedToday = isToday(date.get(Calendar.DAY_OF_MONTH), date)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .border(0.2.dp, Color.LightGray)
                                .background(if (isSelectedToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f) else Color.Transparent)
                                .padding(2.dp)
                        ) {
                            Surface(
                                color = if (isSelectedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectDate(date)
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(2.dp)
                                ) {
                                    Text(
                                        text = SimpleDateFormat("EEE", currentLocale).format(date.time),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = if (isSelectedToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = date.get(Calendar.DAY_OF_MONTH).toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelectedToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                            ) {
                                daySubs.forEach { sub ->
                                    val isRed = sub.isRecorded
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp)
                                            .clickable { onViewItem(sub) },
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sub.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontSize = 9.sp
                                                )
                                                Text(
                                                    text = sub.amount,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 8.sp,
                                                    color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Checkbox(
                                                checked = isRed,
                                                onCheckedChange = { onToggleRecorded(sub) },
                                                modifier = Modifier.size(16.dp).testTag("checkbox_sub_cal_${sub.name}"),
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = Color.White,
                                                    checkmarkColor = RecordedCalendarColor
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "day" -> {
                val daySubs = getSubscriptionsForDate(calendarState)

                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                ) {
                    if (daySubs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No subscriptions due on this date.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        daySubs.forEach { sub ->
                            val isRed = sub.isRecorded
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clickable { onViewItem(sub) }
                                    .testTag("day_view_item_${sub.name}"),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = sub.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (isRed) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    color = Color.White,
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Text(
                                                        text = "RECORDED",
                                                        color = RecordedCalendarColor,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        fontSize = 9.sp
                                                    )
                                                }
                                            }
                                        }
                                        if (sub.account.isNotBlank()) {
                                            Text(text = "Account: ${sub.account}", style = MaterialTheme.typography.bodySmall, color = if (isRed) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            text = "${sub.amount} • Due: ${sub.dueDate} (${sub.period.replace("_", " ").uppercase()})", 
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isRed) Color.White else MaterialTheme.colorScheme.primary
                                        )
                                        if (sub.memo.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(text = "Memo: ${sub.memo}", style = MaterialTheme.typography.bodySmall, color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = isRed,
                                            onCheckedChange = { onToggleRecorded(sub) },
                                            modifier = Modifier.testTag("checkbox_sub_day_${sub.name}"),
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = if (isRed) Color.White else MaterialTheme.colorScheme.primary,
                                                checkmarkColor = if (isRed) RecordedCalendarColor else Color.White
                                            )
                                        )
                                        Icon(Icons.Default.ChevronRight, contentDescription = "View Details", tint = if (isRed) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun isToday(day: Int, calendar: java.util.Calendar): Boolean {
    val today = java.util.Calendar.getInstance()
    return today.get(java.util.Calendar.DAY_OF_MONTH) == day &&
           today.get(java.util.Calendar.MONTH) == calendar.get(java.util.Calendar.MONTH) &&
           today.get(java.util.Calendar.YEAR) == calendar.get(java.util.Calendar.YEAR)
}

@Composable
fun TopHeader(email: String, title: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title, 
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag("header_${title.lowercase().replace(" ", "_")}")
        )
        TextButton(onClick = { Firebase.auth.signOut() }) { Text("Sign Out") }
    }
    Text(text = "Logged in as: $email", style = MaterialTheme.typography.bodySmall)
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun SearchBar(query: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = query, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search...") }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onValueChange("") }) { Icon(Icons.Default.Clear, null) } },
        singleLine = true
    )
    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun PasswordCard(item: PwEntity, onCopy: () -> Unit, onView: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("password_card_${item.vendor}")) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.vendor, style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.account.isNotBlank()) {
                        Text(text = item.account, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (item.memo.isNotBlank()) {
                        if (item.account.isNotBlank()) Text(" • ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Icon(Icons.Default.HelpOutline, contentDescription = "Has Memo", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Row {
                IconButton(onClick = onCopy, modifier = Modifier.testTag("btn_copy")) { Icon(Icons.Default.ContentCopy, null) }
                IconButton(onClick = onView, modifier = Modifier.testTag("btn_view")) { Icon(Icons.Default.Visibility, null) }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("btn_edit")) { Icon(Icons.Default.Edit, null) }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("btn_delete")) { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun ExpenseCard(
    item: ExpenseWithDetails,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleRecorded: ((Expense) -> Unit)? = null
) {
    val isRed = item.expense.isRecorded
    val vendorLabel = item.vendorName ?: "Unknown"
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("expense_card_$vendorLabel"),
        colors = CardDefaults.cardColors(
            containerColor = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.surface,
            contentColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = item.vendorName ?: "Unknown Vendor", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${item.categoryName ?: "No Category"} • ${formatPrice(item.expense.amount)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isRed) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.expense.memo.isNotBlank()) {
                    Text(
                        text = item.expense.memo,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = item.expense.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleRecorded != null) {
                    Checkbox(
                        checked = isRed,
                        onCheckedChange = { onToggleRecorded(item.expense) },
                        modifier = Modifier.testTag("checkbox_exp_recorded"),
                        colors = CheckboxDefaults.colors(
                            checkedColor = if (isRed) Color.White else MaterialTheme.colorScheme.primary,
                            checkmarkColor = if (isRed) RecordedCalendarColor else Color.White
                        )
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("btn_edit_exp")) {
                    Icon(Icons.Default.Edit, null, tint = if (isRed) Color.White else MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("btn_delete_exp")) {
                    Icon(Icons.Default.Delete, null, tint = if (isRed) Color.White else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

private sealed class WorkoutFormMode {
    data object Add : WorkoutFormMode()
    data class Edit(val workout: SwimWorkout) : WorkoutFormMode()
}

@Composable
fun SwimScreen(
    userId: String,
    userEmail: String,
    onFullScreenFormChange: (Boolean) -> Unit = {}
) {
    var sessions by remember { mutableStateOf(listOf<SwimSession>()) }
    var workouts by remember { mutableStateOf(listOf<SwimWorkout>()) }
    var workoutSets by remember { mutableStateOf(listOf<SwimWorkoutSet>()) }

    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf("log") } // "log", "calendar", "workouts"
    var showAddDialog by remember { mutableStateOf(false) }
    var entryToEdit by remember { mutableStateOf<SwimSession?>(null) }
    var entryToDelete by remember { mutableStateOf<SwimSession?>(null) }
    val scope = rememberCoroutineScope()
    val isMockUser = userId.startsWith("debug_")

    val userKeysResult = remember(userId, userEmail) {
        try {
            Result.success(if (isMockUser) emptyList() else swimUserKeys(userId, userEmail))
        } catch (e: Exception) {
            Log.e("PW_CRASH", "Swim user key resolution crashed", e)
            Result.failure(e)
        }
    }

    val userKeys = userKeysResult.getOrElse { emptyList() }
    if (userKeysResult.isFailure) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Swim screen failed to load", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Check Android Studio Logcat for PW_CRASH", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    if (!isMockUser) {
        Log.e("PW_SYNC", "Swim screen userKeys=$userKeys userId=$userId userEmail=$userEmail")

        DisposableEffect(userKeys) {
            val listeners = mutableListOf<Pair<DatabaseReference, ValueEventListener>>()
            val sessionMap = mutableMapOf<String, MutableMap<String, SwimSession>>()
            val workoutMap = mutableMapOf<String, MutableMap<String, SwimWorkout>>()
            val setMap = mutableMapOf<String, MutableMap<String, SwimWorkoutSet>>()

            userKeys.forEach { key ->
                val legacySessionRefs = listOf(
                    Firebase.realtimeDbRef.child("users").child(key).child("swimSessions"),
                    Firebase.realtimeDbRef.child("users").child(key).child("swim_sessions"),
                    Firebase.realtimeDbRef.child("users").child(key).child("swim"),
                    Firebase.realtimeDbRef.child("users").child(key).child("swim_data"),
                    Firebase.realtimeDbRef.child("swimSessions").child(key),
                    Firebase.realtimeDbRef.child("swim_sessions").child(key),
                    Firebase.realtimeDbRef.child("swim").child(key),
                    Firebase.realtimeDbRef.child("swim_data").child(key)
                )

                val refsSessions = legacySessionRefs.distinctBy { it.toString() }
                refsSessions.forEach { ref ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val pathKey = ref.toString()
                            try {
                                Log.e("PW_SYNC", "Swim sessions path=$pathKey children=${snapshot.childrenCount}")
                                val pathMap = mutableMapOf<String, SwimSession>()
                                for (child in snapshot.children) {
                                    val date = normalizeSwimDate(child.child("date").value?.toString() ?: "")
                                    val meters = child.child("meters").value?.toString() ?: ""
                                    val miles = child.child("miles").value?.toString() ?: calculateMilesFromMeters(meters)
                                    val stroke = child.child("stroke").value?.toString() ?: ""
                                    val note = child.child("note").value?.toString() ?: ""
                                    val extra = child.child("extra").value?.toString() ?: ""
                                    val workoutId = child.child("remoteWorkoutId").value?.toString() ?: child.child("workoutId").value?.toString()
                                    val workoutName = child.child("workoutName").value?.toString() ?: child.child("name").value?.toString()

                                    val childKey = child.key ?: UUID.randomUUID().toString()
                                    pathMap[childKey] = SwimSession(
                                        id = childKey,
                                        date = date,
                                        meters = meters,
                                        miles = miles,
                                        stroke = stroke,
                                        note = note,
                                        extra = extra,
                                        workoutId = workoutId,
                                        workoutName = workoutName
                                    )
                                }
                                sessionMap[pathKey] = pathMap
                                val merged = sessionMap.values.flatMap { it.values }.distinctBy { it.id }.sortedByDescending { it.date }
                                scope.launch(Dispatchers.Main) { sessions = merged }
                            } catch (e: Exception) {
                                Log.e("PW_SYNC", "Swim sessions parse failed for path=$pathKey", e)
                            }
                        }
                        override fun onCancelled(error: DatabaseError) {
                            Log.e("PW_SYNC", "Swim sessions listener error: ${error.message}")
                        }
                    }
                    ref.addValueEventListener(listener)
                    listeners.add(ref to listener)
                }

                val refsWorkouts = listOf(
                    Firebase.realtimeDbRef.child("users").child(key).child("swimWorkouts"),
                    Firebase.realtimeDbRef.child("users").child(key).child("swim_workouts"),
                    Firebase.realtimeDbRef.child("users").child(key).child("workouts"),
                    Firebase.realtimeDbRef.child("swimWorkouts").child(key),
                    Firebase.realtimeDbRef.child("swim_workouts").child(key),
                    Firebase.realtimeDbRef.child("workouts").child(key)
                ).distinctBy { it.toString() }
                refsWorkouts.forEach { ref ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val pathKey = ref.toString()
                            try {
                                Log.e("PW_SYNC", "Swim workouts path=$pathKey children=${snapshot.childrenCount}")
                                val pathMap = mutableMapOf<String, SwimWorkout>()
                                for (child in snapshot.children) {
                                    val name = child.child("name").value?.toString() ?: ""
                                    val note = child.child("note").value?.toString() ?: ""
                                    val setCount = (child.child("setCount").value as? Number)?.toInt() ?: 0
                                    val childKey = child.key ?: UUID.randomUUID().toString()
                                    pathMap[childKey] = SwimWorkout(id = childKey, name = name, note = note, setCount = setCount)
                                }
                                workoutMap[pathKey] = pathMap
                                val merged = workoutMap.values.flatMap { it.values }.distinctBy { it.id }.sortedBy { it.name }
                                scope.launch(Dispatchers.Main) { workouts = merged }
                            } catch (e: Exception) {
                                Log.e("PW_SYNC", "Swim workouts parse failed for path=$pathKey", e)
                            }
                        }
                        override fun onCancelled(error: DatabaseError) {
                            Log.e("PW_SYNC", "Swim workouts listener error: ${error.message}")
                        }
                    }
                    ref.addValueEventListener(listener)
                    listeners.add(ref to listener)
                }

                val refsSets = listOf(
                    Firebase.realtimeDbRef.child("users").child(key).child("swimWorkoutSets"),
                    Firebase.realtimeDbRef.child("users").child(key).child("swim_sets"),
                    Firebase.realtimeDbRef.child("users").child(key).child("sets"),
                    Firebase.realtimeDbRef.child("swimWorkoutSets").child(key),
                    Firebase.realtimeDbRef.child("swim_sets").child(key),
                    Firebase.realtimeDbRef.child("sets").child(key)
                ).distinctBy { it.toString() }
                refsSets.forEach { ref ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val pathKey = ref.toString()
                            try {
                                Log.e("PW_SYNC", "Swim sets path=$pathKey children=${snapshot.childrenCount}")
                                val pathMap = mutableMapOf<String, SwimWorkoutSet>()
                                for (child in snapshot.children) {
                                    val workoutId = child.child("remoteWorkoutId").value?.toString() ?: child.child("workoutId").value?.toString() ?: ""
                                    val distance = child.child("distance").value?.toString() ?: ""
                                    val description = child.child("description").value?.toString() ?: ""
                                    val splitTotal = child.child("splitTotal").value?.toString() ?: ""
                                    val equipment = child.child("equipment").value?.toString() ?: ""
                                    val fins = child.child("fins").value?.toString() ?: ""
                                    val sortOrder = (child.child("sortOrder").value as? Number)?.toInt() ?: 0
                                    val childKey = child.key ?: UUID.randomUUID().toString()
                                    pathMap[childKey] = SwimWorkoutSet(
                                        id = childKey,
                                        workoutId = workoutId,
                                        distance = distance,
                                        description = description,
                                        splitTotal = splitTotal,
                                        equipment = equipment,
                                        fins = fins,
                                        sortOrder = sortOrder
                                    )
                                }
                                setMap[pathKey] = pathMap
                                val merged = setMap.values.flatMap { it.values }.distinctBy { it.id }.sortedBy { it.sortOrder }
                                scope.launch(Dispatchers.Main) { workoutSets = merged }
                            } catch (e: Exception) {
                                Log.e("PW_SYNC", "Swim sets parse failed for path=$pathKey", e)
                            }
                        }
                        override fun onCancelled(error: DatabaseError) {
                            Log.e("PW_SYNC", "Swim sets listener error: ${error.message}")
                        }
                    }
                    ref.addValueEventListener(listener)
                    listeners.add(ref to listener)
                }
            }

            onDispose {
                listeners.forEach { (ref, listener) -> ref.removeEventListener(listener) }
            }
        }
    }

    val filtered = remember(sessions, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) sessions
        else sessions.filter {
            it.date.lowercase().contains(q) ||
                it.meters.contains(q) ||
                it.miles.contains(q) ||
                it.note.lowercase().contains(q) ||
                it.stroke.lowercase().contains(q) ||
                (it.workoutName ?: "").lowercase().contains(q)
        }
    }

    val totalMeters = remember(filtered) { filtered.sumOf { parseMetersNumber(it.meters) } }
    val totalMiles = remember(filtered) { filtered.sumOf { parseMetersNumber(it.miles) } }

    var workoutFormMode by remember { mutableStateOf<WorkoutFormMode?>(null) }
    var workoutToDelete by remember { mutableStateOf<SwimWorkout?>(null) }

    LaunchedEffect(workoutFormMode) {
        onFullScreenFormChange(workoutFormMode != null)
    }
    DisposableEffect(Unit) {
        onDispose { onFullScreenFormChange(false) }
    }

    if (showAddDialog) {
        SwimSessionDialog(
            title = "Add Swim Session",
            workouts = workouts,
            onDismiss = { showAddDialog = false },
            onSave = { date, meters, miles, stroke, note, extra, workoutId, workoutName ->
                val newSession = SwimSession(
                    id = UUID.randomUUID().toString(),
                    date = date,
                    meters = meters,
                    miles = miles,
                    stroke = stroke,
                    note = note,
                    extra = extra,
                    workoutId = workoutId,
                    workoutName = workoutName
                )
                if (isMockUser) {
                    sessions = listOf(newSession) + sessions
                } else {
                    Firebase.realtimeDbRef.child("users").child(userId).child("swim_sessions").push().setValue(newSession)
                }
                showAddDialog = false
            }
        )
    }

    entryToEdit?.let { session ->
        SwimSessionDialog(
            title = "Edit Swim Session",
            initialSession = session,
            workouts = workouts,
            onDismiss = { entryToEdit = null },
            onSave = { date, meters, miles, stroke, note, extra, workoutId, workoutName ->
                val updated = session.copy(
                    date = date,
                    meters = meters,
                    miles = miles,
                    stroke = stroke,
                    note = note,
                    extra = extra,
                    workoutId = workoutId,
                    workoutName = workoutName
                )
                if (isMockUser) {
                    sessions = sessions.map { if (it.id == session.id) updated else it }
                } else {
                    session.id?.let { id ->
                        Firebase.realtimeDbRef.child("users").child(userId).child("swim_sessions").child(id).setValue(updated)
                    }
                }
                entryToEdit = null
            }
        )
    }

    entryToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            title = { Text("Delete Swim Session?") },
            text = { Text("Delete session on ${session.date} (${session.meters}m)?") },
            confirmButton = {
                Button(
                    onClick = {
                        if (isMockUser) {
                            sessions = sessions.filter { it.id != session.id }
                        } else {
                            session.id?.let { id ->
                                Firebase.realtimeDbRef.child("users").child(userId).child("swim_sessions").child(id).removeValue()
                            }
                        }
                        entryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_swim")
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { entryToDelete = null }) { Text("Cancel") } }
        )
    }

    val closeWorkoutForm = {
        workoutFormMode = null
    }
    val saveWorkoutForm: (SwimWorkout, List<SwimWorkoutSet>) -> Unit = { updatedWorkout, updatedSets ->
        val wId = updatedWorkout.id?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString()
        val finalWorkout = updatedWorkout.copy(id = wId, setCount = updatedSets.size)

        if (isMockUser) {
            val otherWorkouts = workouts.filter { it.id != wId }
            val otherSets = workoutSets.filter { it.workoutId != wId }
            workouts = otherWorkouts + finalWorkout
            workoutSets = otherSets + updatedSets
        } else {
            Firebase.realtimeDbRef.child("users").child(userId).child("swim_workouts").child(wId).setValue(finalWorkout)
            workoutSets.filter { it.workoutId == wId }.forEach { oldSet ->
                oldSet.id?.let { sid ->
                    Firebase.realtimeDbRef.child("users").child(userId).child("swim_sets").child(sid).removeValue()
                }
            }
            updatedSets.forEach { newSet ->
                val sid = newSet.id?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString()
                val setWithId = newSet.copy(id = sid, workoutId = wId)
                Firebase.realtimeDbRef.child("users").child(userId).child("swim_sets").child(sid).setValue(setWithId)
            }
        }
        closeWorkoutForm()
    }
    val logWorkoutFromTemplate: (SwimWorkout) -> Unit = { workout ->
        val sets = workoutSets.filter { it.workoutId == workout.id }
        val workoutMeters = calculateWorkoutTotalMeters(sets)
        closeWorkoutForm()
        entryToEdit = SwimSession(
            date = todayIsoDate(),
            meters = if (workoutMeters > 0) workoutMeters.toInt().toString() else "",
            miles = calculateMilesFromMeters(if (workoutMeters > 0) workoutMeters.toInt().toString() else ""),
            workoutId = workout.id,
            workoutName = workout.name,
            note = workout.name
        )
        showAddDialog = true
    }
    val duplicateWorkout: (SwimWorkout) -> Unit = { w ->
        val newId = UUID.randomUUID().toString()
        val clonedWorkout = w.copy(id = newId, name = "Copy of ${w.name.ifBlank { "Workout" }}")
        val sets = workoutSets.filter { it.workoutId == w.id }.sortedBy { it.sortOrder }
        val clonedSets = sets.map { s ->
            s.copy(id = UUID.randomUUID().toString(), workoutId = newId)
        }

        if (isMockUser) {
            workouts = workouts + clonedWorkout
            workoutSets = workoutSets + clonedSets
        } else {
            Firebase.realtimeDbRef.child("users").child(userId).child("swim_workouts").child(newId).setValue(clonedWorkout)
            clonedSets.forEach { cs ->
                cs.id?.let { csid ->
                    Firebase.realtimeDbRef.child("users").child(userId).child("swim_sets").child(csid).setValue(cs)
                }
            }
        }
        closeWorkoutForm()
    }

    workoutToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { workoutToDelete = null },
            title = { Text("Delete Swim Workout?") },
            text = { Text("Delete '${target.name.ifBlank { "Untitled" }}' and all of its sets?") },
            confirmButton = {
                Button(
                    onClick = {
                        val wId = target.id
                        if (wId != null) {
                            if (isMockUser) {
                                workouts = workouts.filter { it.id != wId }
                                workoutSets = workoutSets.filter { it.workoutId != wId }
                            } else {
                                Firebase.realtimeDbRef.child("users").child(userId).child("swim_workouts").child(wId).removeValue()
                                workoutSets.filter { it.workoutId == wId }.forEach { s ->
                                    s.id?.let { sid ->
                                        Firebase.realtimeDbRef.child("users").child(userId).child("swim_sets").child(sid).removeValue()
                                    }
                                }
                            }
                        }
                        workoutToDelete = null
                        closeWorkoutForm()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_workout")
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { workoutToDelete = null }) { Text("Cancel") } }
        )
    }

    val workoutFormModeValue = workoutFormMode
    if (workoutFormModeValue != null) {
        val targetWorkout = when (workoutFormModeValue) {
            is WorkoutFormMode.Add -> SwimWorkout()
            is WorkoutFormMode.Edit -> workoutFormModeValue.workout
        }
        val currentSets = workoutSets.filter { it.workoutId == targetWorkout.id }.sortedBy { it.sortOrder }
        SwimWorkoutForm(
            workout = targetWorkout,
            existingSets = currentSets,
            isNew = workoutFormModeValue is WorkoutFormMode.Add,
            onDismiss = closeWorkoutForm,
            onSave = saveWorkoutForm,
            onLog = if (workoutFormModeValue is WorkoutFormMode.Edit) {
                { logWorkoutFromTemplate(targetWorkout) }
            } else null,
            onDuplicate = if (workoutFormModeValue is WorkoutFormMode.Edit) {
                { duplicateWorkout(targetWorkout) }
            } else null,
            onDelete = if (workoutFormModeValue is WorkoutFormMode.Edit) {
                { workoutToDelete = targetWorkout }
            } else null
        )
    } else Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (viewMode == "workouts") {
                        workoutFormMode = WorkoutFormMode.Add
                    } else {
                        showAddDialog = true
                    }
                },
                containerColor = Color(0xFF0288D1),
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.testTag("fab_add_swim")
            ) {
                Icon(Icons.Default.Add, contentDescription = if (viewMode == "workouts") "Add Swim Workout" else "Add Swim Session")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            TopHeader(email = userEmail, title = "Swim Log")

            Surface(
                tonalElevation = 2.dp,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Sessions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(text = "${filtered.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Meters", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(text = "${totalMeters.toInt()} m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "Miles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(text = String.format(Locale.US, "%.2f mi", totalMiles), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                listOf("log" to "Log", "calendar" to "Calendar", "workouts" to "Workouts").forEach { (mode, label) ->
                    FilterChip(
                        selected = viewMode == mode,
                        onClick = { viewMode = mode },
                        label = { Text(label) },
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("btn_swim_mode_$mode")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            when (viewMode) {
                "log" -> {
                    SearchBar(searchQuery) { searchQuery = it }

                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filtered.size, key = { index -> swimSessionListKey(filtered[index], index) }) { index ->
                            val item = filtered[index]
                            SwimSessionCard(
                                item = item,
                                onEdit = { entryToEdit = item },
                                onDelete = { entryToDelete = item }
                            )
                        }
                    }
                }

                "calendar" -> {
                    Box(modifier = Modifier.weight(1f)) {
                        SwimCalendarView(
                            sessions = filtered,
                            onAddSessionForDate = { isoDate ->
                                entryToEdit = SwimSession(date = isoDate)
                                showAddDialog = true
                            },
                            onEditSession = { sess -> entryToEdit = sess },
                            onDeleteSession = { sess -> entryToDelete = sess }
                        )
                    }
                }

                "workouts" -> {
                    Box(modifier = Modifier.weight(1f)) {
                        SwimWorkoutsView(
                            workouts = workouts,
                            workoutSets = workoutSets,
                            onSelectWorkout = { workoutFormMode = WorkoutFormMode.Edit(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SwimSessionCard(item: SwimSession, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("swim_card_${item.date}_${item.meters}")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${formatDateForDisplay(item.date)} • ${item.meters} m (${item.miles} mi)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.stroke.isNotBlank()) {
                    Text(text = "Stroke: ${item.stroke}", style = MaterialTheme.typography.bodyMedium)
                }
                if (!item.workoutName.isNullOrBlank()) {
                    Text(
                        text = "Workout: ${item.workoutName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (item.note.isNotBlank() || item.extra.isNotBlank()) {
                    Text(
                        text = listOf(item.note, item.extra).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("btn_edit_swim")) { Icon(Icons.Default.Edit, null) }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("btn_delete_swim")) { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
fun SwimSessionDialog(
    title: String,
    initialSession: SwimSession? = null,
    workouts: List<SwimWorkout>,
    onDismiss: () -> Unit,
    onSave: (date: String, meters: String, miles: String, stroke: String, note: String, extra: String, workoutId: String?, workoutName: String?) -> Unit
) {
    var date by remember { mutableStateOf(initialSession?.date?.ifBlank { todayIsoDate() } ?: todayIsoDate()) }
    var mode by remember { mutableStateOf(if (initialSession?.workoutId != null) "workout" else "line") }
    var selectedWorkoutId by remember { mutableStateOf(initialSession?.workoutId) }
    var meters by remember { mutableStateOf(initialSession?.meters ?: "") }
    var miles by remember { mutableStateOf(initialSession?.miles ?: "") }
    var stroke by remember { mutableStateOf(initialSession?.stroke ?: "") }
    var note by remember { mutableStateOf(initialSession?.note ?: "") }
    var extra by remember { mutableStateOf(initialSession?.extra ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    listOf("line" to "Single Line", "workout" to "Workout Template").forEach { (m, label) ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { 
                                mode = m 
                                if (m == "line") selectedWorkoutId = null
                            },
                            label = { Text(label) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    modifier = Modifier.fillMaxWidth().testTag("input_swim_date")
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (mode == "workout") {
                    Text("Select Workout:", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    workouts.forEach { w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { 
                                    selectedWorkoutId = w.id 
                                    if (note.isBlank()) note = w.name
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedWorkoutId == w.id,
                                onClick = { 
                                    selectedWorkoutId = w.id 
                                    if (note.isBlank()) note = w.name
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = w.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = meters,
                    onValueChange = { 
                        meters = it 
                        miles = calculateMilesFromMeters(it)
                    },
                    label = { Text("Meters") },
                    modifier = Modifier.fillMaxWidth().testTag("input_swim_meters")
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = miles,
                    onValueChange = { miles = it },
                    label = { Text("Miles") },
                    modifier = Modifier.fillMaxWidth().testTag("input_swim_miles")
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (mode == "line") {
                    OutlinedTextField(
                        value = stroke,
                        onValueChange = { stroke = it },
                        label = { Text("Stroke (free, IM, breast...)") },
                        modifier = Modifier.fillMaxWidth().testTag("input_swim_stroke")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth().testTag("input_swim_note")
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = extra,
                    onValueChange = { extra = it },
                    label = { Text("Extra") },
                    modifier = Modifier.fillMaxWidth().testTag("input_swim_extra")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (date.isNotBlank() && meters.isNotBlank()) {
                        val wName = workouts.find { it.id == selectedWorkoutId }?.name
                        onSave(date, meters, miles, stroke, note, extra, selectedWorkoutId, wName)
                    }
                },
                modifier = Modifier.testTag("btn_save_swim")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_swim")) { Text("Cancel") }
        }
    )
}

@Composable
fun SwimCalendarView(
    sessions: List<SwimSession>,
    onAddSessionForDate: (String) -> Unit = {},
    onEditSession: (SwimSession) -> Unit = {},
    onDeleteSession: (SwimSession) -> Unit = {}
) {
    var calendarState by remember { mutableStateOf(Calendar.getInstance()) }
    var reportMode by remember { mutableStateOf("month") } // "year", "month", "week", "day"
    val currentLocale = remember { Locale.getDefault() }

    // Helper to calculate sessions for a given calendar filter
    fun getSessionsForYear(year: Int): List<SwimSession> {
        return sessions.filter { s ->
            if (s.date.length >= 4) {
                s.date.substring(0, 4).toIntOrNull() == year
            } else false
        }
    }

    fun getSessionsForMonth(year: Int, monthIndex: Int): List<SwimSession> {
        val monthStr = String.format(Locale.US, "%02d", monthIndex + 1)
        val prefix = String.format(Locale.US, "%04d-%s", year, monthStr)
        return sessions.filter { s ->
            s.date.startsWith(prefix) || formatDateForDisplay(s.date).endsWith("/$year") && formatDateForDisplay(s.date).startsWith("${monthIndex + 1}/")
        }
    }

    fun getSessionsForDay(year: Int, monthIndex: Int, day: Int): List<SwimSession> {
        val targetIso = String.format(Locale.US, "%04d-%02d-%02d", year, monthIndex + 1, day)
        val targetDisplay = "${monthIndex + 1}/$day/$year"
        return sessions.filter { s -> s.date == targetIso || formatDateForDisplay(s.date) == targetDisplay }
    }

    fun getSessionsForWeek(cal: Calendar): List<SwimSession> {
        val (start, end) = getWeekDateRange(cal)
        return sessions.filter { s ->
            try {
                val parts = s.date.split("-")
                if (parts.size == 3) {
                    val sCal = Calendar.getInstance().apply {
                        set(Calendar.YEAR, parts[0].toInt())
                        set(Calendar.MONTH, parts[1].toInt() - 1)
                        set(Calendar.DAY_OF_MONTH, parts[2].toInt())
                    }
                    !sCal.before(start) && !sCal.after(end)
                } else false
            } catch (_: Exception) { false }
        }
    }

    val currentYear = calendarState.get(Calendar.YEAR)
    val currentMonth = calendarState.get(Calendar.MONTH)
    val currentDay = calendarState.get(Calendar.DAY_OF_MONTH)

    val activeSessions = remember(sessions, reportMode, calendarState) {
        when (reportMode) {
            "year" -> getSessionsForYear(currentYear)
            "month" -> getSessionsForMonth(currentYear, currentMonth)
            "week" -> getSessionsForWeek(calendarState)
            "day" -> getSessionsForDay(currentYear, currentMonth, currentDay)
            else -> sessions
        }
    }

    val totalMeters = remember(activeSessions) { activeSessions.sumOf { parseMetersNumber(it.meters) } }
    val totalMiles = remember(activeSessions) { activeSessions.sumOf { parseMetersNumber(it.miles) } }

    Column(modifier = Modifier.fillMaxSize()) {
        // Navigation Bar
        Surface(
            tonalElevation = 2.dp,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        val newCal = calendarState.clone() as Calendar
                        when (reportMode) {
                            "year" -> newCal.add(Calendar.YEAR, -1)
                            "month" -> newCal.add(Calendar.MONTH, -1)
                            "week" -> newCal.add(Calendar.WEEK_OF_YEAR, -1)
                            "day" -> newCal.add(Calendar.DAY_OF_YEAR, -1)
                        }
                        calendarState = newCal
                    }) { Icon(Icons.Default.ChevronLeft, contentDescription = "Previous") }

                    Text(
                        text = formatCalendarHeaderTitle(reportMode, calendarState),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(onClick = {
                        val newCal = calendarState.clone() as Calendar
                        when (reportMode) {
                            "year" -> newCal.add(Calendar.YEAR, 1)
                            "month" -> newCal.add(Calendar.MONTH, 1)
                            "week" -> newCal.add(Calendar.WEEK_OF_YEAR, 1)
                            "day" -> newCal.add(Calendar.DAY_OF_YEAR, 1)
                        }
                        calendarState = newCal
                    }) { Icon(Icons.Default.ChevronRight, contentDescription = "Next") }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("day" to "Day", "week" to "Week", "month" to "Month", "year" to "Year").forEach { (m, label) ->
                            FilterChip(
                                selected = reportMode == m,
                                onClick = { reportMode = m },
                                label = { Text(label) }
                            )
                        }
                    }
                    TextButton(onClick = { calendarState = Calendar.getInstance() }) {
                        Text("Today")
                    }
                }
            }
        }

        // Metrics Banner for Active Report Level
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Sessions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${activeSessions.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Distance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("${totalMeters.toInt()} m", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Miles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(String.format(Locale.US, "%.2f mi", totalMiles), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Report View
        Box(modifier = Modifier.weight(1f)) {
            when (reportMode) {
                "year" -> {
                    // 12 Month Summary Grid
                    val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(12) { monthIdx ->
                            val monthSessions = getSessionsForMonth(currentYear, monthIdx)
                            val mTotalMeters = monthSessions.sumOf { parseMetersNumber(it.meters) }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val newCal = calendarState.clone() as Calendar
                                        newCal.set(Calendar.MONTH, monthIdx)
                                        calendarState = newCal
                                        reportMode = "month"
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (monthSessions.isNotEmpty()) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(monthNames[monthIdx], style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${monthSessions.size} sessions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        text = "${mTotalMeters.toInt()} m",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mTotalMeters > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }

                "month" -> {
                    val daysInMonth = calendarState.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val firstDayOfMonth = (calendarState.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                    val firstDayOfWeek = firstDayOfMonth.get(Calendar.DAY_OF_WEEK)

                    val days = remember(calendarState) {
                        val list = mutableListOf<Int?>()
                        repeat(firstDayOfWeek - 1) { list.add(null) }
                        for (i in 1..daysInMonth) { list.add(i) }
                        while (list.size % 7 != 0) { list.add(null) }
                        list
                    }

                    val sessionsByDay = remember(sessions, currentMonth, currentYear) {
                        val map = mutableMapOf<Int, List<SwimSession>>()
                        for (day in 1..31) {
                            val matched = getSessionsForDay(currentYear, currentMonth, day)
                            if (matched.isNotEmpty()) map[day] = matched
                        }
                        map
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                            listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach {
                                Text(
                                    text = it,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        val rows = days.chunked(7)
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            rows.forEach { rowDays ->
                                Row(modifier = Modifier.fillMaxWidth().height(80.dp)) {
                                    rowDays.forEach { day ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(80.dp)
                                                .border(0.2.dp, Color.LightGray)
                                                .background(
                                                    if (day != null && isToday(day, calendarState)) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
                                                    else Color.Transparent
                                                )
                                                .clickable(enabled = day != null) {
                                                    if (day != null) {
                                                        val newCal = calendarState.clone() as Calendar
                                                        newCal.set(Calendar.DAY_OF_MONTH, day)
                                                        calendarState = newCal
                                                        reportMode = "day"
                                                    }
                                                }
                                                .padding(2.dp)
                                        ) {
                                            if (day != null) {
                                                val daySessions = sessionsByDay[day] ?: emptyList()
                                                val dayMeters = daySessions.sumOf { parseMetersNumber(it.meters) }

                                                Column {
                                                    Text(
                                                        text = day.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isToday(day, calendarState)) FontWeight.Bold else FontWeight.Normal,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )

                                                    if (dayMeters > 0) {
                                                        Surface(
                                                            color = MaterialTheme.colorScheme.primary,
                                                            shape = RoundedCornerShape(2.dp),
                                                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = "${dayMeters.toInt()}m",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = Color.White,
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                textAlign = TextAlign.Center,
                                                                modifier = Modifier.padding(1.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "week" -> {
                    val (weekStart, _) = getWeekDateRange(calendarState)
                    val daysOfWeek = (0..6).map { i ->
                        (weekStart.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, i) }
                    }

                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            daysOfWeek.forEach { dayCal ->
                                val daySessions = getSessionsForDay(dayCal.get(Calendar.YEAR), dayCal.get(Calendar.MONTH), dayCal.get(Calendar.DAY_OF_MONTH))
                                val dayMeters = daySessions.sumOf { parseMetersNumber(it.meters) }
                                val dayName = SimpleDateFormat("EEE", currentLocale).format(dayCal.time)
                                val dayNum = dayCal.get(Calendar.DAY_OF_MONTH)

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            calendarState = dayCal
                                            reportMode = "day"
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (dayMeters > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(dayName, style = MaterialTheme.typography.labelSmall)
                                        Text("$dayNum", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (dayMeters > 0) {
                                            Text("${dayMeters.toInt()}m", fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Text("Week Swim Sessions (${activeSessions.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))

                        if (activeSessions.isEmpty()) {
                            Text("No swim sessions recorded for this week.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(activeSessions.size, key = { index -> swimSessionListKey(activeSessions[index], index) }) { index ->
                                    val session = activeSessions[index]
                                    SwimSessionCard(
                                        item = session,
                                        onEdit = { onEditSession(session) },
                                        onDelete = { onDeleteSession(session) }
                                    )
                                }
                            }
                        }
                    }
                }

                "day" -> {
                    val dateIso = toIsoDate(calendarState)
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { reportMode = "month" }) {
                                Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Back to Month")
                            }

                            Button(onClick = { onAddSessionForDate(dateIso) }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("+ Add Session for Date")
                            }
                        }

                        if (activeSessions.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("No sessions recorded on ${formatDateForDisplay(dateIso)}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(onClick = { onAddSessionForDate(dateIso) }) {
                                        Text("Add Swim Session")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(activeSessions.size, key = { index -> swimSessionListKey(activeSessions[index], index) }) { index ->
                                    val session = activeSessions[index]
                                    SwimSessionCard(
                                        item = session,
                                        onEdit = { onEditSession(session) },
                                        onDelete = { onDeleteSession(session) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SwimWorkoutsView(
    workouts: List<SwimWorkout>,
    workoutSets: List<SwimWorkoutSet>,
    onSelectWorkout: (SwimWorkout) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(workouts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) workouts
        else workouts.filter {
            it.name.lowercase().contains(q) || it.note.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SearchBar(searchQuery) { searchQuery = it }
        Spacer(modifier = Modifier.height(8.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (searchQuery.isBlank()) "No workout templates yet. Tap '+' to add a workout." else "No workouts match your search.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered.size, key = { index -> swimWorkoutListKey(filtered[index], index) }) { index ->
                    val w = filtered[index]
                    val sets = workoutSets.filter { it.workoutId == w.id }.sortedBy { it.sortOrder }
                    val totalMeters = calculateWorkoutTotalMeters(sets)

                    SwimWorkoutCard(
                        workout = w,
                        sets = sets,
                        totalMeters = totalMeters,
                        onSelect = { onSelectWorkout(w) }
                    )
                }
            }
        }
    }
}

@Composable
fun SwimWorkoutCard(
    workout: SwimWorkout,
    sets: List<SwimWorkoutSet>,
    totalMeters: Double,
    onSelect: () -> Unit
) {
    Card(
        onClick = onSelect,
        modifier = Modifier.fillMaxWidth().testTag("workout_card_${workout.name}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workout.name.ifBlank { "Untitled Workout" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${totalMeters.toInt()}m • ${sets.size} ${if (sets.size == 1) "set" else "sets"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (workout.note.isNotBlank()) {
                    Text(
                        text = workout.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Edit workout",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwimWorkoutForm(
    workout: SwimWorkout = SwimWorkout(),
    existingSets: List<SwimWorkoutSet> = emptyList(),
    isNew: Boolean = workout.id.isNullOrBlank(),
    onDismiss: () -> Unit,
    onSave: (SwimWorkout, List<SwimWorkoutSet>) -> Unit,
    onLog: (() -> Unit)? = null,
    onDuplicate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val originalName = remember(workout.id, workout.name) { workout.name }
    val originalNote = remember(workout.id, workout.note) { workout.note }
    val originalSets = remember(workout.id, existingSets) { existingSets.map { it } }

    var name by remember(workout.id, workout.name) { mutableStateOf(workout.name) }
    var note by remember(workout.id, workout.note) { mutableStateOf(workout.note) }
    var setsList by remember(workout.id, existingSets) { mutableStateOf(existingSets.toList()) }
    var editingSet by remember { mutableStateOf<SwimWorkoutSet?>(null) }
    var showAddSet by remember { mutableStateOf(false) }
    var actionsOpen by remember { mutableStateOf(false) }
    var discardPromptVisible by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val hasUnsavedChanges = workoutFormHasUnsavedChanges(
        originalName = originalName,
        originalNote = originalNote,
        originalSets = originalSets,
        name = name,
        note = note,
        sets = setsList
    )

    val requestDismiss = {
        if (hasUnsavedChanges) {
            discardPromptVisible = true
        } else {
            currentOnDismiss()
        }
    }

    val closeSetForm = {
        showAddSet = false
        editingSet = null
    }

    BackHandler(enabled = !discardPromptVisible) {
        if (showAddSet || editingSet != null) closeSetForm() else requestDismiss()
    }

    if (discardPromptVisible) {
        AlertDialog(
            onDismissRequest = { discardPromptVisible = false },
            title = { Text("Discard changes?") },
            text = { Text("You have unsaved workout changes. Discard them?") },
            confirmButton = {
                Button(
                    onClick = {
                        discardPromptVisible = false
                        currentOnDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_discard_workout")
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(
                    onClick = { discardPromptVisible = false },
                    modifier = Modifier.testTag("btn_keep_editing_workout")
                ) { Text("Keep Editing") }
            }
        )
    }

    if (showAddSet || editingSet != null) {
        SwimSetEditForm(
            initialSet = editingSet,
            workoutId = workout.id ?: "",
            onDismiss = closeSetForm,
            onSave = { savedSet ->
                if (editingSet == null) {
                    setsList = setsList + savedSet.copy(sortOrder = setsList.size)
                } else {
                    val idx = setsList.indexOfFirst { it.id == savedSet.id }
                    if (idx >= 0) {
                        setsList = setsList.toMutableList().also { it[idx] = savedSet }
                    }
                }
                closeSetForm()
            }
        )
    } else Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add Workout" else "Edit Workout") },
                navigationIcon = {
                    IconButton(onClick = requestDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = requestDismiss,
                        modifier = Modifier.testTag("btn_cancel_workout")
                    ) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            if (name.isNotBlank()) {
                                onSave(workout.copy(name = name, note = note), setsList)
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.testTag("btn_save_workout")
                    ) { Text("Save") }
                    if (onLog != null || onDuplicate != null || onDelete != null) {
                        Box {
                            IconButton(
                                onClick = { actionsOpen = true },
                                modifier = Modifier.testTag("btn_workout_form_menu")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                                if (onLog != null) {
                                    DropdownMenuItem(
                                        text = { Text("Log Workout") },
                                        onClick = { actionsOpen = false; onLog() },
                                        modifier = Modifier.testTag("btn_log_workout")
                                    )
                                }
                                if (onDuplicate != null) {
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        onClick = { actionsOpen = false; onDuplicate() },
                                        modifier = Modifier.testTag("btn_duplicate_workout")
                                    )
                                }
                                if (onDelete != null) {
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        onClick = { actionsOpen = false; onDelete() },
                                        modifier = Modifier.testTag("btn_delete_workout")
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        modifier = Modifier.testTag("workout_form")
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = 16.dp)
                .fillMaxSize()
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Workout Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_workout_name")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note / Goal") },
                modifier = Modifier.fillMaxWidth().testTag("input_workout_note")
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sets (${setsList.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                TextButton(
                    onClick = { showAddSet = true },
                    modifier = Modifier.testTag("btn_add_set")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text("Add Set")
                }
            }

            if (setsList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No sets yet. Tap Add Set to build this workout.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(setsList.size, key = { index -> swimSetListKey(setsList[index], index) }) { index ->
                        val setRow = setsList[index]
                        SwimSetSummaryCard(
                            setRow = setRow,
                            canMoveUp = index > 0,
                            canMoveDown = index < setsList.lastIndex,
                            onEdit = { editingSet = setRow },
                            onMoveUp = {
                                val list = setsList.toMutableList()
                                val temp = list[index]
                                list[index] = list[index - 1].copy(sortOrder = index)
                                list[index - 1] = temp.copy(sortOrder = index - 1)
                                setsList = list
                            },
                            onMoveDown = {
                                val list = setsList.toMutableList()
                                val temp = list[index]
                                list[index] = list[index + 1].copy(sortOrder = index)
                                list[index + 1] = temp.copy(sortOrder = index + 1)
                                setsList = list
                            },
                            onDelete = {
                                setsList = setsList.toMutableList().also { it.removeAt(index) }
                                    .mapIndexed { i, s -> s.copy(sortOrder = i) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SwimSetSummaryCard(
    setRow: SwimWorkoutSet,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Card(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth().testTag("set_card_${setRow.id ?: setRow.distance}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatSetSummaryText(setRow),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Set actions")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menuOpen = false; onEdit() })
                    DropdownMenuItem(
                        text = { Text("Move Up") },
                        onClick = { menuOpen = false; onMoveUp() },
                        enabled = canMoveUp
                    )
                    DropdownMenuItem(
                        text = { Text("Move Down") },
                        onClick = { menuOpen = false; onMoveDown() },
                        enabled = canMoveDown
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwimSetEditForm(
    initialSet: SwimWorkoutSet?,
    workoutId: String,
    onDismiss: () -> Unit,
    onSave: (SwimWorkoutSet) -> Unit
) {
    var distance by remember { mutableStateOf(initialSet?.distance ?: "") }
    var description by remember { mutableStateOf(initialSet?.description ?: "") }
    var splitTotal by remember { mutableStateOf(initialSet?.splitTotal ?: "") }
    var equipment by remember { mutableStateOf(initialSet?.equipment ?: "") }
    var fins by remember { mutableStateOf(initialSet?.fins ?: "") }

    val canSave = distance.isNotBlank() || description.isNotBlank()

    BackHandler(onBack = onDismiss)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initialSet == null) "Add Set" else "Edit Set") },
                navigationIcon = {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_set")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (canSave) {
                                val setItem = (initialSet ?: SwimWorkoutSet(
                                    id = UUID.randomUUID().toString(),
                                    workoutId = workoutId
                                )).copy(
                                    distance = distance,
                                    description = description,
                                    splitTotal = splitTotal,
                                    equipment = equipment,
                                    fins = fins
                                )
                                onSave(setItem)
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.testTag("btn_save_set")
                    ) { Text("Save") }
                }
            )
        },
        modifier = Modifier.testTag("set_form")
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            OutlinedTextField(
                value = distance,
                onValueChange = { distance = it },
                label = { Text("Distance in meters (e.g., 200, 4x100)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_set_distance")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Stroke (e.g., Warmup, IM, Kick)") },
                modifier = Modifier.fillMaxWidth().testTag("input_set_description")
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = splitTotal,
                onValueChange = { splitTotal = it },
                label = { Text("Split / Interval (e.g., 3:00, @1:30)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = equipment,
                onValueChange = { equipment = it },
                label = { Text("Equipment (Paddles, Buoy, Snorkel)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = fins,
                onValueChange = { fins = it },
                label = { Text("Fins (Yes, Short fins, No)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun SubscriptionCard(
    item: Subscription,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleRecorded: ((Subscription) -> Unit)? = null
) {
    val isRed = item.isRecorded
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("sub_card_${item.name}"),
        colors = CardDefaults.cardColors(
            containerColor = if (isRed) RecordedCalendarColor else MaterialTheme.colorScheme.surface,
            contentColor = if (isRed) Color.White else MaterialTheme.colorScheme.onSurface
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = item.name, style = MaterialTheme.typography.titleLarge)
                    if (isRed) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "RECORDED",
                                color = RecordedCalendarColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 9.sp
                            )
                        }
                    }
                }
                Text(
                    text = "${item.amount} • Due: ${item.dueDate} (${item.period.uppercase()})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isRed) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.month.isNotBlank() || item.calendarDate.isNotBlank()) {
                    Text(
                        text = "Month: ${item.month.ifBlank { "-" }} • Cal: ${item.calendarDate.ifBlank { "-" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRed) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onToggleRecorded != null) {
                    Checkbox(
                        checked = item.isRecorded,
                        onCheckedChange = { onToggleRecorded(item) },
                        modifier = Modifier.testTag("checkbox_sub_recorded"),
                        colors = CheckboxDefaults.colors(
                            checkedColor = if (isRed) Color.White else MaterialTheme.colorScheme.primary,
                            checkmarkColor = if (isRed) RecordedCalendarColor else Color.White
                        )
                    )
                }
                IconButton(onClick = onView, modifier = Modifier.testTag("btn_view_sub")) {
                    Icon(Icons.Default.Visibility, null, tint = if (isRed) Color.White else MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("btn_edit_sub")) {
                    Icon(Icons.Default.Edit, null, tint = if (isRed) Color.White else MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("btn_delete_sub")) {
                    Icon(Icons.Default.Delete, null, tint = if (isRed) Color.White else MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
fun EntryDialog(
    title: String,
    initialVendor: String = "",
    initialAccount: String = "",
    initialPassword: String = "",
    initialMemo: String = "",
    existingRecords: List<PwEntity> = emptyList(),
    userEmail: String = "",
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var vendor by remember { mutableStateOf(initialVendor) }
    var account by remember { mutableStateOf(initialAccount) }
    var password by remember { mutableStateOf(initialPassword) }
    var memo by remember { mutableStateOf(initialMemo) }
    var originalPassword by remember { mutableStateOf(initialPassword) }
    var selectedPasswordLength by remember { mutableStateOf(12) }

    var showAccountSuggestions by remember { mutableStateOf(false) }
    val accountSuggestions = remember(existingRecords, account, userEmail) {
        getAccountSuggestions(existingRecords, account, defaultAccount = userEmail)
    }

    val clipboardManager = LocalClipboardManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(
                value = vendor, 
                onValueChange = { vendor = it }, 
                label = { Text("Vendor") }, 
                modifier = Modifier.fillMaxWidth().testTag("input_vendor")
            )
            Spacer(modifier = Modifier.height(8.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = account,
                    onValueChange = {
                        account = it
                        showAccountSuggestions = true
                    },
                    label = { Text("Account") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        accountSuggestions.firstOrNull()?.let { account = it }
                        showAccountSuggestions = false
                        keyboardController?.hide()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_account")
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) showAccountSuggestions = true
                        }
                )

                if (showAccountSuggestions && accountSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_suggestions_card"),
                        shape = RoundedCornerShape(8.dp),
                        tonalElevation = 4.dp,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "Suggested Accounts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            accountSuggestions.forEach { suggestion ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                        .clickable {
                                            account = suggestion
                                            showAccountSuggestions = false
                                            keyboardController?.hide()
                                        }
                                        .testTag("suggestion_$suggestion"),
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (account == suggestion) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (account == suggestion) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = memo, 
                onValueChange = { memo = it }, 
                label = { Text("Memo (Questions/Answers)") }, 
                modifier = Modifier.fillMaxWidth().testTag("input_memo")
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (title.contains("Edit")) {
                OutlinedTextField(value = originalPassword, onValueChange = { originalPassword = it }, label = { Text("Original Password") }, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { IconButton(onClick = { 
                        clipboardManager.setText(AnnotatedString(originalPassword))
                        safeToast(context, "Copied")
                    }) { Icon(Icons.Default.ContentCopy, null) } })
                Spacer(modifier = Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = password, 
                onValueChange = { password = it }, 
                label = { Text("Password") }, 
                modifier = Modifier.fillMaxWidth().testTag("input_password"),
                trailingIcon = { Row {
                    IconButton(onClick = { 
                        clipboardManager.setText(AnnotatedString(password))
                        safeToast(context, "Copied")
                    }) { Icon(Icons.Default.ContentCopy, null) }
                    IconButton(onClick = { password = generateStrongPassword(selectedPasswordLength) }) { Icon(Icons.Default.VpnKey, null) }
                } })
            Spacer(modifier = Modifier.height(8.dp))

            // Length options row (12 - 14 chars, defaulting to 12)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Length:", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(12, 13, 14).forEach { len ->
                        FilterChip(
                            selected = selectedPasswordLength == len,
                            onClick = { selectedPasswordLength = len },
                            label = { Text("$len") },
                            modifier = Modifier.testTag("chip_pw_length_$len")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { password = generateStrongPassword(selectedPasswordLength) }, 
                modifier = Modifier.fillMaxWidth().testTag("btn_generate_password")
            ) { 
                Text("Generate Strong Password (${selectedPasswordLength} chars)") 
            }
        }
    }, 
    confirmButton = { 
        Button(
            onClick = { if (vendor.isNotBlank() && password.isNotBlank()) onSave(vendor, account, password, memo) },
            modifier = Modifier.testTag("dialog_save")
        ) { Text("Save") } 
    }, 
    dismissButton = { 
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("dialog_cancel")
        ) { Text("Cancel") } 
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDialog(
    initialVendorId: String? = null,
    initialCategoryId: String? = null,
    initialAmount: String = "",
    initialDate: String = "",
    initialMemo: String = "",
    initialIsRecorded: Boolean = false,
    categories: List<Category>,
    vendors: List<Vendor>,
    onDismiss: () -> Unit,
    onSave: (String?, String?, String, String, String, Boolean) -> Unit,
    onAddCategory: (String) -> Unit,
    onAddVendor: (String, Boolean) -> Unit,
    onManageCategories: () -> Unit = {},
    onManageVendors: () -> Unit = {}
) {
    var selectedVendorId by remember { mutableStateOf(initialVendorId) }
    var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
    var amount by remember { mutableStateOf(initialAmount) }
    var memo by remember { mutableStateOf(initialMemo) }
    var isRecorded by remember { mutableStateOf(initialIsRecorded) }
    
    // Date Picker State
    var showDatePicker by remember { mutableStateOf(false) }
    val initialDateMillis = remember(initialDate) {
        if (initialDate.isNotEmpty()) {
            try {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf.parse(initialDate)?.time
            } catch (e: Exception) { null }
        } else null
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis ?: System.currentTimeMillis())
    val formattedDate = remember(datePickerState.selectedDateMillis) {
        datePickerState.selectedDateMillis?.let {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.format(java.util.Date(it))
        } ?: initialDate
    }

    var catExpanded by remember { mutableStateOf(false) }
    var venExpanded by remember { mutableStateOf(false) }
    var showAddCatDialog by remember { mutableStateOf(false) }
    var showAddVenDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    if (showAddCatDialog) {
        AlertDialog(
            onDismissRequest = { showAddCatDialog = false },
            title = { Text("Add Category") },
            text = { OutlinedTextField(newName, { newName = it }, label = { Text("Category Name") }) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        onAddCategory(newName.trim())
                        newName = ""
                        showAddCatDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddCatDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddVenDialog) {
        var isBusinessVen by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddVenDialog = false },
            title = { Text("Add Vendor") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Vendor Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_vendor_name")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isBusinessVen = !isBusinessVen }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = isBusinessVen,
                            onCheckedChange = { isBusinessVen = it },
                            modifier = Modifier.testTag("checkbox_vendor_business")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Business", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        onAddVendor(newName.trim(), isBusinessVen)
                        newName = ""
                        showAddVenDialog = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddVenDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(onDismissRequest = onDismiss, title = { Text("Expense Details") }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            // Vendor Dropdown
            val sortedVendors = remember(vendors) {
                vendors.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            }
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedButton(onClick = { venExpanded = true }, modifier = Modifier.fillMaxWidth().testTag("btn_expense_vendor")) {
                    val ven = vendors.find { it.remoteId == selectedVendorId }
                    Text(ven?.let { if (it.isBusiness) "${it.name} (Business)" else it.name } ?: "Select Vendor")
                }
                DropdownMenu(expanded = venExpanded, onDismissRequest = { venExpanded = false }) {
                    DropdownMenuItem(text = { Text("+ Add New Vendor", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { venExpanded = false; showAddVenDialog = true })
                    DropdownMenuItem(text = { Text("Manage Vendors...", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { venExpanded = false; onManageVendors() })
                    HorizontalDivider()
                    sortedVendors.forEach { v ->
                        DropdownMenuItem(
                            text = { Text(if (v.isBusiness) "${v.name} (Business)" else v.name) },
                            onClick = { selectedVendorId = v.remoteId; venExpanded = false }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("+ Add New Vendor", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { venExpanded = false; showAddVenDialog = true })
                    DropdownMenuItem(text = { Text("Manage Vendors...", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { venExpanded = false; onManageVendors() })
                }
            }

            // Category Dropdown
            val sortedCategoriesInModal = remember(categories) {
                categories.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            }
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedButton(onClick = { catExpanded = true }, modifier = Modifier.fillMaxWidth().testTag("btn_expense_category")) {
                    Text(categories.find { it.remoteId == selectedCategoryId }?.name ?: "Select Category")
                }
                DropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                    DropdownMenuItem(text = { Text("+ Add New Category", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { catExpanded = false; showAddCatDialog = true })
                    DropdownMenuItem(text = { Text("Manage Categories...", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { catExpanded = false; onManageCategories() })
                    HorizontalDivider()
                    sortedCategoriesInModal.forEach { c ->
                        DropdownMenuItem(text = { Text(c.name) }, onClick = { selectedCategoryId = c.remoteId; catExpanded = false })
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("+ Add New Category", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { catExpanded = false; showAddCatDialog = true })
                    DropdownMenuItem(text = { Text("Manage Categories...", color = MaterialTheme.colorScheme.primary) }, 
                        onClick = { catExpanded = false; onManageCategories() })
                }
            }

            OutlinedTextField(
                value = amount, 
                onValueChange = { amount = it }, 
                label = { Text("Amount") }, 
                modifier = Modifier.fillMaxWidth().testTag("input_expense_amount")
            )
            
            // Date Picker Trigger
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Icon(Icons.Default.DateRange, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Date: $formattedDate")
            }

            OutlinedTextField(
                value = memo, 
                onValueChange = { memo = it }, 
                label = { Text("Memo") }, 
                modifier = Modifier.fillMaxWidth().testTag("input_expense_memo")
            )

            // Recorded Checkbox
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Recorded", style = MaterialTheme.typography.bodyLarge)
                Checkbox(
                    checked = isRecorded,
                    onCheckedChange = { isRecorded = it },
                    modifier = Modifier.testTag("checkbox_expense_dialog_recorded")
                )
            }
        }
    }, 
    confirmButton = {
        Button(
            onClick = { onSave(selectedVendorId, selectedCategoryId, amount, formattedDate, memo, isRecorded) },
            modifier = Modifier.testTag("btn_save_expense")
        ) { Text("Save") }
    }, 
    dismissButton = {
        TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_expense")) { Text("Cancel") }
    })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDialog(
    initialName: String = "", 
    initialAccount: String = "", 
    initialAmount: String = "", 
    initialDueDate: String = "", 
    initialPeriod: String = "monthly",
    initialMonth: String = "",
    initialCalendarDate: String = "",
    initialMemo: String = "", 
    initialIsActive: Boolean = true,
    initialIsRecorded: Boolean = false,
    onDismiss: () -> Unit, 
    onSave: (String, String, String, String, String, String, String, String, Boolean, Boolean) -> Unit
) {
    var n by remember { mutableStateOf(initialName) }
    var a by remember { mutableStateOf(initialAccount) }
    var am by remember { mutableStateOf(initialAmount) }
    var p by remember { mutableStateOf(initialPeriod) }
    var mth by remember { mutableStateOf(initialMonth.ifEmpty { "January" }) }
    var m by remember { mutableStateOf(initialMemo) }
    var isActive by remember { mutableStateOf(initialIsActive) }
    var isRecorded by remember { mutableStateOf(initialIsRecorded) }

    val months = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    
    // Parse initial due date components for dropdowns
    val initialDay = if (initialPeriod == "annual" || initialPeriod == "every two months") {
        initialDueDate.split(" ").getOrNull(1)?.filter { it.isDigit() } ?: "1"
    } else {
        initialDueDate.filter { it.isDigit() }.ifEmpty { "1" }
    }
    val initialDueMonth = if (initialPeriod == "annual" || initialPeriod == "every two months") initialDueDate.split(" ").firstOrNull() ?: "January" else "January"

    var selectedDueMonth by remember { mutableStateOf(initialDueMonth) }
    var selectedDueDay by remember { mutableStateOf(initialDay) }

    // Calendar Grid State
    var showDatePicker by remember { mutableStateOf(false) }
    val initialCDMillis = remember(initialCalendarDate) {
        if (initialCalendarDate.isNotEmpty()) {
            try {
                val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                sdf.parse(initialCalendarDate)?.time
            } catch (e: Exception) { null }
        } else null
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialCDMillis ?: System.currentTimeMillis())
    val formattedCD = remember(datePickerState.selectedDateMillis) {
        datePickerState.selectedDateMillis?.let {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
            sdf.format(java.util.Date(it))
        } ?: initialCalendarDate
    }

    var periodExpanded by remember { mutableStateOf(false) }
    var dueMonthExpanded by remember { mutableStateOf(false) }
    var dueDayExpanded by remember { mutableStateOf(false) }
    var mthExpanded by remember { mutableStateOf(false) }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = { TextButton(onClick = { showDatePicker = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(onDismissRequest = onDismiss, title = { Text("Subscription Management v2") }, text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Log.d("PW_DEBUG", "Opening SubscriptionDialog - Month: $mth, Calendar: $formattedCD")
            OutlinedTextField(n, {n=it}, label={Text("Name")}, modifier=Modifier.fillMaxWidth().testTag("input_sub_name"))
            OutlinedTextField(a, {a=it}, label={Text("Account")}, modifier=Modifier.fillMaxWidth().testTag("input_sub_account"))
            OutlinedTextField(am, {am=it}, label={Text("Amount")}, modifier=Modifier.fillMaxWidth().testTag("input_sub_amount"))
            
            // Period Selection
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedTextField(
                    value = p.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } },
                    onValueChange = { },
                    label = { Text("Period") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_sub_period"),
                    trailingIcon = { IconButton(onClick = { periodExpanded = true }) { Icon(Icons.Default.ArrowDropDown, null) } }
                )
                DropdownMenu(expanded = periodExpanded, onDismissRequest = { periodExpanded = false }) {
                    DropdownMenuItem(text = { Text("Monthly") }, onClick = { p = "monthly"; periodExpanded = false })
                    DropdownMenuItem(text = { Text("Every two months") }, onClick = { p = "every two months"; periodExpanded = false })
                    DropdownMenuItem(text = { Text("Annual") }, onClick = { p = "annual"; periodExpanded = false })
                }
            }

            // Due Date Month (If Annual or Every two months)
            if (p == "annual" || p == "every two months") {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    OutlinedTextField(
                        value = selectedDueMonth,
                        onValueChange = { },
                        label = { Text("Due Month") },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().testTag("input_sub_due_month"),
                        trailingIcon = { IconButton(onClick = { dueMonthExpanded = true }) { Icon(Icons.Default.ArrowDropDown, null) } }
                    )
                    DropdownMenu(expanded = dueMonthExpanded, onDismissRequest = { dueMonthExpanded = false }) {
                        months.forEach { month ->
                            DropdownMenuItem(text = { Text(month) }, onClick = { selectedDueMonth = month; dueMonthExpanded = false })
                        }
                    }
                }
            }

            // Due Date Day
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedTextField(
                    value = "${selectedDueDay}${getOrdinal(selectedDueDay)}",
                    onValueChange = { },
                    label = { Text("Due Day") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_sub_due_day"),
                    trailingIcon = { IconButton(onClick = { dueDayExpanded = true }) { Icon(Icons.Default.ArrowDropDown, null) } }
                )
                DropdownMenu(expanded = dueDayExpanded, onDismissRequest = { dueDayExpanded = false }) {
                    (1..31).forEach { day ->
                        val dayStr = day.toString()
                        DropdownMenuItem(text = { Text("$dayStr${getOrdinal(dayStr)}") }, onClick = { selectedDueDay = dayStr; dueDayExpanded = false })
                    }
                }
            }

            // Month Selection Dropdown
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedTextField(
                    value = mth,
                    onValueChange = { },
                    label = { Text("Month") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_sub_month_dropdown"),
                    trailingIcon = { IconButton(onClick = { mthExpanded = true }) { Icon(Icons.Default.ArrowDropDown, null) } },
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                )
                // Make the whole field clickable
                Box(modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { mthExpanded = true }
                )
                
                DropdownMenu(expanded = mthExpanded, onDismissRequest = { mthExpanded = false }) {
                    months.forEach { monthName ->
                        DropdownMenuItem(text = { Text(monthName) }, onClick = { mth = monthName; mthExpanded = false })
                    }
                }
            }

            // Calendar Selection (DatePicker)
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                OutlinedTextField(
                    value = formattedCD,
                    onValueChange = { },
                    label = { Text("Calendar") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_sub_calendar"),
                    trailingIcon = { IconButton(onClick = { showDatePicker = true }) { Icon(Icons.Default.CalendarToday, null) } }
                )
                // Make the whole field clickable to show the calendar grid
                Box(modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { showDatePicker = true }
                )
            }

            OutlinedTextField(m, {m=it}, label={Text("Memo")}, modifier=Modifier.fillMaxWidth().testTag("input_sub_memo"))
            
            // Active/Inactive state switch
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Active", style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = isActive,
                    onCheckedChange = { isActive = it },
                    modifier = Modifier.testTag("switch_sub_dialog_active")
                )
            }

            // Recorded state checkbox
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Recorded", style = MaterialTheme.typography.bodyLarge)
                Checkbox(
                    checked = isRecorded,
                    onCheckedChange = { isRecorded = it },
                    modifier = Modifier.testTag("checkbox_sub_dialog_recorded")
                )
            }
        }
    }, 
    confirmButton = { 
        Button(
            onClick = { 
                val finalDueDate = if (p == "annual" || p == "every two months") "$selectedDueMonth ${selectedDueDay}${getOrdinal(selectedDueDay)}" else "${selectedDueDay}${getOrdinal(selectedDueDay)}"
                onSave(n, a, am, finalDueDate, p, mth, formattedCD, m, isActive, isRecorded)
            },
            modifier = Modifier.testTag("btn_save_sub")
        ) { Text("Save") } 
    }, 
    dismissButton = { 
        TextButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("btn_cancel_sub")
        ) { Text("Cancel") } 
    })
}

@Composable
fun ViewSubscriptionDialog(item: Subscription, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, 
        title = { Text(item.name, modifier = Modifier.testTag("view_sub_title")) }, 
        text = {
            Column {
                if (item.account.isNotBlank()) Text("Account: ${item.account}", style = MaterialTheme.typography.bodyLarge)
                Text("Amount: ${item.amount}", style = MaterialTheme.typography.bodyLarge)
                Text("Period: ${item.period.split(" ").joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }}", style = MaterialTheme.typography.bodyLarge)
                Text("Due Date: ${item.dueDate}", style = MaterialTheme.typography.bodyLarge)
                if (item.month.isNotBlank()) Text("Month: ${item.month}", style = MaterialTheme.typography.bodyLarge)
                if (item.calendarDate.isNotBlank()) Text("Calendar: ${item.calendarDate}", style = MaterialTheme.typography.bodyLarge)
                Text("Status: ${if (item.isActive) "Active" else "Inactive"}", style = MaterialTheme.typography.bodyLarge)
                Text("Recorded: ${if (item.isRecorded) "Yes" else "No"}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                if (item.memo.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Memo: ${item.memo}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }, 
        confirmButton = { 
            Button(onClick = onDismiss, modifier = Modifier.testTag("btn_view_sub_close")) { Text("Close") } 
        }
    )
}

@Composable
fun ViewPasswordDialog(entity: PwEntity, onDismiss: () -> Unit, onCopy: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(entity.vendor, modifier = Modifier.testTag("view_title")) }, text = {
        Column {
            if (entity.account.isNotBlank()) Text("Account: ${entity.account}", style = MaterialTheme.typography.bodyLarge)
            if (entity.memo.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text("Memo:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(entity.memo, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("view_memo"))
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text("Password:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(entity.pw, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("view_password"))
        }
    }, 
    confirmButton = { 
        Button(onClick = onCopy, modifier = Modifier.testTag("btn_view_copy")) { 
            Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(8.dp)); Text("Copy") 
        } 
    }, 
    dismissButton = { 
        TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_view_close")) { 
            Text("Close") 
        } 
    })
}

fun generateStrongPassword(length: Int = 12): String {
    val charPool = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*()-_=+"
    return (1..length).map { charPool.random() }.joinToString("")
}

@Composable
fun ManageItemsDialog(
    title: String,
    items: List<Pair<String, String>>, // ID to Name
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onAdd: (String) -> Unit
) {
    var itemToRename by remember { mutableStateOf<Pair<String, String>?>(null) }
    var newNameText by remember { mutableStateOf("") }
    var addItemText by remember { mutableStateOf("") }

    if (itemToRename != null) {
        AlertDialog(
            onDismissRequest = { itemToRename = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    value = newNameText,
                    onValueChange = { newNameText = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    modifier = Modifier.testTag("input_rename_item")
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newNameText.isNotBlank()) {
                        itemToRename?.let { onRename(it.first, newNameText) }
                        itemToRename = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { itemToRename = null }) { Text("Cancel") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                // Add New Item Row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = addItemText,
                        onValueChange = { addItemText = it },
                        modifier = Modifier.weight(1f).testTag("input_manage_add"),
                        placeholder = { Text("Add new...") },
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (addItemText.isNotBlank()) {
                                onAdd(addItemText)
                                addItemText = ""
                            }
                        },
                        modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }

                Box(modifier = Modifier.sizeIn(maxHeight = 400.dp)) {
                    LazyColumn {
                        items(items) { (id, name) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("manage_row_$name"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = name, modifier = Modifier.weight(1f))
                                Row {
                                    IconButton(onClick = {
                                        itemToRename = id to name
                                        newNameText = name
                                    }, modifier = Modifier.testTag("btn_manage_rename")) {
                                        Icon(Icons.Default.Edit, contentDescription = "Rename", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = { onDelete(id) }, modifier = Modifier.testTag("btn_manage_delete")) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun VendorEditDialog(
    vendor: Vendor? = null,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(vendor?.name ?: "") }
    var isBusiness by remember { mutableStateOf(vendor?.isBusiness ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (vendor == null) "Add Vendor" else "Edit Vendor") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Vendor Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("input_vendor_name")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isBusiness = !isBusiness }
                        .padding(vertical = 4.dp)
                ) {
                    Checkbox(
                        checked = isBusiness,
                        onCheckedChange = { isBusiness = it },
                        modifier = Modifier.testTag("checkbox_vendor_business")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Business Vendor", style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(name.trim(), isBusiness)
                    }
                },
                modifier = Modifier.testTag("btn_save_vendor")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_vendor")) { Text("Cancel") }
        }
    )
}

@Composable
fun ManageVendorsDialog(
    vendors: List<Vendor>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit,
    onSaveVendor: (id: String?, name: String, isBusiness: Boolean) -> Unit
) {
    var editingVendor by remember { mutableStateOf<Vendor?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    if (showAddDialog || editingVendor != null) {
        val target = editingVendor
        VendorEditDialog(
            vendor = target,
            onDismiss = {
                showAddDialog = false
                editingVendor = null
            },
            onSave = { name, isBusiness ->
                onSaveVendor(target?.remoteId, name, isBusiness)
                showAddDialog = false
                editingVendor = null
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Manage Vendors")
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("btn_manage_vendor_add")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Vendor")
                }
            }
        },
        text = {
            if (vendors.isEmpty()) {
                Text("No vendors added yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Box(modifier = Modifier.sizeIn(maxHeight = 400.dp)) {
                    LazyColumn {
                        items(vendors.size) { index ->
                            val v = vendors[index]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("manage_row_${v.name}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = v.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (v.isBusiness) {
                                        Text(
                                            text = "Business",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingVendor = v },
                                        modifier = Modifier.testTag("btn_manage_vendor_edit")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Vendor", modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(
                                        onClick = { onDelete(v.remoteId) },
                                        modifier = Modifier.testTag("btn_manage_vendor_delete")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete Vendor",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        }
    )
}

