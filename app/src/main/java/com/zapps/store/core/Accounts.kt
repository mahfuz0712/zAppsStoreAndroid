package com.zapps.store.core

import android.accounts.AbstractAccountAuthenticator
import android.accounts.Account
import android.accounts.AccountAuthenticatorResponse
import android.accounts.AccountManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import com.zapps.store.MainActivity
import com.zapps.store.R

/** Lists the signed in user under Settings > Accounts. Tokens stay in the app's private storage. */
object Accounts {
    private fun type(context: Context) = context.getString(R.string.account_type)

    private fun all(context: Context): Array<Account> =
        AccountManager.get(context).getAccountsByType(type(context))

    fun add(context: Context, email: String) {
        runCatching {
            all(context).filter { it.name != email }.forEach { remove(context, it) }
            if (all(context).isEmpty()) AccountManager.get(context).addAccountExplicitly(Account(email, type(context)), null, null)
        }
    }

    fun exists(context: Context): Boolean = runCatching { all(context).isNotEmpty() }.getOrDefault(false)

    fun removeAll(context: Context) {
        runCatching { all(context).forEach { remove(context, it) } }
    }

    @Suppress("DEPRECATION")
    private fun remove(context: Context, account: Account) {
        val manager = AccountManager.get(context)
        if (Build.VERSION.SDK_INT >= 22) manager.removeAccountExplicitly(account)
        else manager.removeAccount(account, null, null)
    }
}

private class StoreAuthenticator(private val context: Context) : AbstractAccountAuthenticator(context) {
    /** "Add account" in Android settings opens the sign in screen. */
    override fun addAccount(
        response: AccountAuthenticatorResponse?, accountType: String?, authTokenType: String?,
        requiredFeatures: Array<out String>?, options: Bundle?
    ): Bundle = Bundle().apply {
        putParcelable(
            AccountManager.KEY_INTENT,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_DESTINATION, "signin")
        )
    }

    override fun editProperties(response: AccountAuthenticatorResponse?, accountType: String?): Bundle? = null
    override fun confirmCredentials(response: AccountAuthenticatorResponse?, account: Account?, options: Bundle?): Bundle? = null
    override fun getAuthToken(response: AccountAuthenticatorResponse?, account: Account?, authTokenType: String?, options: Bundle?): Bundle? = null
    override fun getAuthTokenLabel(authTokenType: String?): String? = null
    override fun updateCredentials(response: AccountAuthenticatorResponse?, account: Account?, authTokenType: String?, options: Bundle?): Bundle? = null
    override fun hasFeatures(response: AccountAuthenticatorResponse?, account: Account?, features: Array<out String>?): Bundle =
        Bundle().apply { putBoolean(AccountManager.KEY_BOOLEAN_RESULT, false) }
}

class AuthenticatorService : Service() {
    override fun onBind(intent: Intent?): IBinder? = StoreAuthenticator(this).iBinder
}
