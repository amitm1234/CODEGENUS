package com.example.codegenus

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var googleSignInClient: GoogleSignInClient

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->

        Log.d("LoginDebug", "Result Code = ${result.resultCode}")

        if (result.resultCode != Activity.RESULT_OK) {
            Toast.makeText(
                this,
                "Google Sign-In Cancelled",
                Toast.LENGTH_SHORT
            ).show()
            return@registerForActivityResult
        }

        val data = result.data

        if (data == null) {
            Toast.makeText(
                this,
                "Google Sign-In Failed",
                Toast.LENGTH_LONG
            ).show()
            return@registerForActivityResult
        }

        val task = GoogleSignIn.getSignedInAccountFromIntent(data)

        try {

            val account = task.getResult(ApiException::class.java)

            Log.d("LoginDebug", "Email = ${account.email}")
            Log.d("LoginDebug", "Token Available = ${account.idToken != null}")

            val idToken = account.idToken

            if (idToken == null) {
                Toast.makeText(
                    this,
                    "ID Token is NULL",
                    Toast.LENGTH_LONG
                ).show()
                return@registerForActivityResult
            }

            firebaseAuthWithGoogle(idToken)

        } catch (e: ApiException) {

            Log.e(
                "LoginDebug",
                "Google Error = ${e.statusCode}",
                e
            )

            Toast.makeText(
                this,
                "Google Error : ${e.statusCode}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        val gso = GoogleSignInOptions.Builder(
            GoogleSignInOptions.DEFAULT_SIGN_IN
        )
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        googleSignInClient = GoogleSignIn.getClient(this, gso)

        findViewById<MaterialButton>(R.id.btn_google_signin)
            .setOnClickListener {

                googleSignInClient.signOut().addOnCompleteListener {
                    googleSignInLauncher.launch(
                        googleSignInClient.signInIntent
                    )
                }
            }

        setupTermsAndPrivacy()
    }

    private fun firebaseAuthWithGoogle(idToken: String) {

        val credential =
            GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->

                if (task.isSuccessful) {

                    Log.d("LoginDebug", "Firebase Login Success")

                    saveUserToFirestore(auth.currentUser)

                } else {

                    Log.e(
                        "LoginDebug",
                        "Firebase Failed",
                        task.exception
                    )

                    Toast.makeText(
                        this,
                        task.exception?.message ?: "Firebase Error",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun saveUserToFirestore(user: FirebaseUser?) {

        if (user == null) return

        val userMap = hashMapOf(
            "uid" to user.uid,
            "name" to (user.displayName ?: ""),
            "email" to (user.email ?: ""),
            "photo" to (user.photoUrl?.toString() ?: ""),
            "createdAt" to System.currentTimeMillis()
        )

        firestore.collection("users")
            .document(user.uid)
            .set(userMap, SetOptions.merge())
            .addOnSuccessListener {

                Toast.makeText(
                    this,
                    "Login Successful",
                    Toast.LENGTH_SHORT
                ).show()

                startActivity(
                    Intent(this, HomeActivity::class.java)
                )

                finish()
            }
            .addOnFailureListener { e ->

                Toast.makeText(
                    this,
                    "Firestore : ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun setupTermsAndPrivacy() {

        val tvTerms = findViewById<TextView>(R.id.tv_terms)

        val text = getString(R.string.terms_and_privacy)

        val spannable = SpannableString(text)

        val termsStart = text.indexOf("Terms")
        val termsEnd = termsStart + "Terms of Service".length

        val privacyStart = text.indexOf("Privacy")
        val privacyEnd = privacyStart + "Privacy Policy".length

        val termsClick = object : ClickableSpan() {
            override fun onClick(widget: View) {
                Toast.makeText(
                    this@LoginActivity,
                    "Terms Clicked",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val privacyClick = object : ClickableSpan() {
            override fun onClick(widget: View) {
                Toast.makeText(
                    this@LoginActivity,
                    "Privacy Clicked",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        if (termsStart != -1) {
            spannable.setSpan(
                termsClick,
                termsStart,
                termsEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        if (privacyStart != -1) {
            spannable.setSpan(
                privacyClick,
                privacyStart,
                privacyEnd,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }

        tvTerms.text = spannable
        tvTerms.movementMethod = LinkMovementMethod.getInstance()
    }
}