package com.example.auth

import android.app.Activity
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Normalises a phone number typed by the user into E.164 format.
 * Bangladeshi numbers can be typed as 01XXXXXXXXX, 1XXXXXXXXX, 8801XXXXXXXXX or +8801XXXXXXXXX.
 * Returns null when the number is not valid.
 */
fun normalizePhoneNumber(raw: String): String? {
    val cleaned = raw.filter { it.isDigit() || it == '+' }
    if (cleaned.isEmpty()) return null
    val candidate = when {
        cleaned.startsWith("+") -> cleaned
        cleaned.startsWith("00") -> "+" + cleaned.drop(2)
        cleaned.startsWith("880") -> "+$cleaned"
        cleaned.startsWith("0") -> "+880" + cleaned.drop(1)
        cleaned.startsWith("1") && cleaned.length == 10 -> "+880$cleaned"
        else -> return null
    }
    val valid = Regex("^\\+[1-9][0-9]{7,14}$").matches(candidate)
    if (!valid) return null
    if (candidate.startsWith("+880")) {
        // Bangladeshi mobile numbers: +880 1X XXXXXXXX (10 digits after the country code)
        val national = candidate.removePrefix("+880")
        if (national.length != 10 || !national.startsWith("1")) return null
    }
    return candidate
}

fun startPhoneVerification(
    activity: Activity,
    phoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    codeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    autoVerified: (PhoneAuthCredential) -> Unit,
    failed: (String) -> Unit,
) {
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            autoVerified(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e("PhoneAuth", "Phone verification failed: ${e.message}", e)
            failed(describePhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            codeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumber)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

fun signInWithPhoneCredential(
    credential: PhoneAuthCredential,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    scope.launch {
        try {
            Firebase.auth.signInWithCredential(credential).await()
            Log.i("PhoneAuth", "Phone sign-in succeeded for uid=${Firebase.auth.currentUser?.uid}")
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PhoneAuth", "Phone sign-in failed: ${e.message}", e)
            onError(describePhoneAuthError(e))
        }
    }
}

fun verifySmsCode(
    verificationId: String,
    code: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    val credential = PhoneAuthProvider.getCredential(verificationId, code.trim())
    signInWithPhoneCredential(credential, scope, onSuccess, onError)
}

private fun describePhoneAuthError(e: Exception): String {
    return when (e) {
        is FirebaseAuthInvalidCredentialsException ->
            "ফোন নম্বর বা ভেরিফিকেশন কোড সঠিক নয়। আবার চেষ্টা করুন।"
        is FirebaseTooManyRequestsException ->
            "অনেকবার চেষ্টা করা হয়েছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"
        is FirebaseNetworkException ->
            "ইন্টারনেট সংযোগ নেই। সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"
        is FirebaseAuthException ->
            "ফোন ভেরিফিকেশন ব্যর্থ হয়েছে (${e.errorCode})। ${e.localizedMessage.orEmpty()}".trim()
        else ->
            e.localizedMessage ?: "ফোন ভেরিফিকেশন ব্যর্থ হয়েছে। আবার চেষ্টা করুন।"
    }
}
