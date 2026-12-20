package com.example.security

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PreferencesStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.delay

/** 4 xonali PIN-kodni PBKDF2 bilan xeshlash. Saqlanadigan qiymat: "saltHex:hashHex". */
object PinSecurity {
    const val PIN_LENGTH = 4
    private const val ITERATIONS = 120_000
    private val random = SecureRandom()

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        return "${salt.toHex()}:${derive(pin, salt).toHex()}"
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2 || stored.isBlank()) return false
        val salt = parts[0].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val expected = parts[1].toByteArray()
        return MessageDigest.isEqual(derive(pin, salt).toHex().toByteArray(), expected)
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

/** Klaviaturali PIN ekrani. onComplete: to'g'ri bo'lsa null, xato bo'lsa xabar qaytaradi. */
@Composable
fun PinLockScreen(
    title: String,
    subtitle: String,
    onComplete: (String) -> String?,
    onCancel: (() -> Unit)? = null,
    key: Any? = null,
    onBiometric: (() -> Unit)? = null
) {
    androidx.compose.runtime.key(key) { PinLockContent(title, subtitle, onComplete, onCancel, onBiometric) }
}

@Composable
private fun PinLockContent(
    title: String,
    subtitle: String,
    onComplete: (String) -> String?,
    onCancel: (() -> Unit)?,
    onBiometric: (() -> Unit)?
) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(0) }
    var lockedUntilMs by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val locked = lockedUntilMs > now

    LaunchedEffect(lockedUntilMs) {
        while (lockedUntilMs > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }

    fun submit(pin: String) {
        val result = onComplete(pin)
        entered = ""
        if (result == null) {
            error = null
            failures = 0
        } else {
            failures++
            if (failures >= 5) {
                failures = 0
                lockedUntilMs = System.currentTimeMillis() + 30_000L
                now = System.currentTimeMillis()
                error = "Juda ko'p urinish. 30 soniya kutib qayta urinib ko'ring."
            } else {
                error = result
            }
        }
    }

    fun press(digit: String) {
        if (locked || entered.length >= PinSecurity.PIN_LENGTH) return
        val next = entered + digit
        entered = next
        error = null
        if (next.length == PinSecurity.PIN_LENGTH) submit(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF092C7D), Color(0xFF1F4FC4), Color(0xFF0B2470))
                )
            )
    ) {
        // Bayram fon: qalqon, daraxt, bino va qor (dizayn rasmi)
        Image(
            painter = painterResource(R.drawable.pin_bg_christmas),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Yuqoridagi bo'sh joy: fondagi qalqon ko'rinib turishi uchun
            Spacer(Modifier.height(230.dp))

            // Glass karta: logotip, sarlavha, nuqtalar, klaviatura
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.22f), Color(0xFF1B3FA8).copy(alpha = 0.55f))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(36.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.pin_icon_graduation),
                        contentDescription = null,
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("ITKODERS", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    title,
                    color = Color.White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        subtitle,
                        color = Color(0xFFD6E4FF),
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.width(6.dp))
                    Image(
                        painter = painterResource(R.drawable.pin_icon_lock),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    repeat(PinSecurity.PIN_LENGTH) { i ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                .background(if (i < entered.length) Color.White else Color.Transparent)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        locked -> "Qulf: ${((lockedUntilMs - now) / 1000L + 1).coerceAtLeast(1)} soniya"
                        error != null -> error!!
                        else -> " "
                    },
                    color = if (locked || error != null) Color(0xFFFFB4AB) else Color.Transparent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))

                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { d -> PinKey(label = d, modifier = Modifier.weight(1f), onClick = { press(d) }) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PinKey(label = "⌫", modifier = Modifier.weight(1f), onClick = {
                        if (!locked && entered.isNotEmpty()) {
                            entered = entered.dropLast(1)
                            error = null
                        }
                    })
                    PinKey(label = "0", modifier = Modifier.weight(1f), onClick = { press("0") })
                    PinKey(
                        label = "✓",
                        accent = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!locked && entered.length == PinSecurity.PIN_LENGTH) submit(entered)
                        }
                    )
                }

                if (onBiometric != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(28.dp))
                            .clickable { onBiometric() }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.pin_icon_fingerprint),
                            contentDescription = null,
                            modifier = Modifier.size(60.dp)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Barmoq izi orqali kirish", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            Text("Tez va xavfsiz", color = Color(0xFFD6E4FF), fontSize = 15.sp)
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .width(1.dp)
                                .height(44.dp)
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Image(
                            painter = painterResource(R.drawable.pin_icon_face),
                            contentDescription = null,
                            modifier = Modifier.size(60.dp)
                        )
                    }
                }

                if (onCancel != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Bekor qilish",
                        color = Color(0xFF9CC3FF),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onCancel() }
                            .padding(12.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("ITKODERS • 2026", color = Color(0xFFBFD4FF), fontSize = 14.sp)
        }
    }
}

@Composable
private fun PinKey(
    label: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(29.dp))
            .background(
                if (accent) Brush.verticalGradient(listOf(Color(0xFF60A5FA), Color(0xFF2563EB)))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.12f)))
            )
            .border(
                1.dp,
                if (accent) Color(0xFFBFDBFE) else Color.White.copy(alpha = 0.35f),
                RoundedCornerShape(29.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    }
}

/** Qurilmada mustahkam biometrik (barmoq izi/yuz) sozlanganmi. */
fun biometricAvailable(context: android.content.Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

/** Barmoq izi so'rovi. Muvaffaqiyatli bo'lsa onSuccess chaqiriladi; PIN ga o'tish tugmasi bor. */
fun showBiometricPrompt(activity: FragmentActivity, onSuccess: () -> Unit) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            onSuccess()
        }
    }
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("ITKODERS")
        .setSubtitle("Barmoq izi bilan kirish")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .setNegativeButtonText("PIN kiriting")
        .build()
    prompt.authenticate(info)
}

/** Majburiy PIN o'rnatish: bekor qilib bo'lmaydi, ikki marta kiritiladi. */
@Composable
fun PinSetupScreen(onSave: (String) -> Unit) {
    var step by remember { mutableIntStateOf(1) }
    var first by remember { mutableStateOf("") }
    PinLockScreen(
        key = step,
        title = if (step == 1) "Xavfsizlik uchun PIN-kod o'rnating" else "PIN-kodni qayta kiriting",
        subtitle = if (step == 1) "Ilovaga kirish uchun 4 xonali PIN kerak" else "Tasdiqlash uchun shu PIN ni yana kiriting",
        onComplete = { pin ->
            if (step == 1) {
                first = pin
                step = 2
                null
            } else if (pin == first) {
                onSave(pin)
                null
            } else {
                step = 1
                "PIN mos kelmadi, qaytadan kiriting"
            }
        }
    )
}

/**
 * Ilova qulfi:
 * - PIN hali o'rnatilmagan bo'lsa, PIN o'rnatish majburiy (bekor qilib bo'lmaydi);
 * - PIN bor bo'lsa, ilova ochilganda yoki fon vaqti tanlangan muddatdan oshsa, PIN so'raladi.
 */
@Composable
fun AppPinGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val storedHash by prefs.appPinHash.collectAsStateWithLifecycle(initialValue = null)
    val lockDelaySec by prefs.appPinLockDelaySec.collectAsStateWithLifecycle(initialValue = 0)
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var stoppedAtMs by remember { mutableLongStateOf(0L) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, lockDelaySec) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    // Ekran aylanganda (rotation) qulf yopilmasin
                    val changingConfig = (context as? android.app.Activity)?.isChangingConfigurations == true
                    if (!changingConfig) stoppedAtMs = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_START -> {
                    if (stoppedAtMs > 0L && System.currentTimeMillis() - stoppedAtMs >= lockDelaySec * 1000L) {
                        unlocked = false
                    }
                    stoppedAtMs = 0L
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hash = storedHash
    when {
        // PIN holati hali o'qilmagan: kontentni ko'rsatmaymiz
        hash == null -> Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0B1A5E)))
        // Yangi foydalanuvchi: PIN o'rnatmaguncha ilovaga kirish yo'q
        hash.isBlank() -> PinSetupScreen(onSave = { pin ->
            scope.launch {
                prefs.saveAppPinHash(PinSecurity.hash(pin))
                unlocked = true
            }
        })
        !unlocked -> {
            val activity = context as? FragmentActivity
            val bioOk = activity != null && biometricAvailable(context)
            // Qulf ochilganda barmoq izi so'rovi avtomatik chiqadi
            LaunchedEffect(hash, unlocked) {
                if (bioOk && activity != null) showBiometricPrompt(activity) { unlocked = true }
            }
            PinLockScreen(
                title = "Ilovani qulfdan chiqaring",
                subtitle = "Davom etish uchun PIN-kodni kiriting",
                onBiometric = if (bioOk && activity != null) {
                    { showBiometricPrompt(activity) { unlocked = true } }
                } else null,
                onComplete = { pin ->
                    if (PinSecurity.verify(pin, hash)) {
                        unlocked = true
                        null
                    } else {
                        "Noto'g'ri PIN-kod"
                    }
                }
            )
        }
        else -> content()
    }
}
