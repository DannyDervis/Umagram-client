package com.cusclient

import org.telegram.messenger.R
import org.telegram.messenger.browser.Browser
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.Components.BulletinFactory

object CusLinks {

    /** Репозиторий Umagram (публичная версия, исходники). */
    const val GITHUB = "https://github.com/DannyDervis/Umagram-client"

    @JvmStatic
    fun openGithub(fragment: BaseFragment) {
        val activity = fragment.parentActivity ?: return
        if (GITHUB.isNotEmpty()) {
            Browser.openUrl(activity, GITHUB)
        } else {
            BulletinFactory.of(fragment).createSimpleBulletin(R.raw.info, "Страница Umagram на GitHub скоро откроется").show()
        }
    }
}
