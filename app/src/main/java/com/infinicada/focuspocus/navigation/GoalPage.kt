package com.infinicada.focuspocus.navigation

import android.content.Context
import android.content.Intent
import com.infinicada.focuspocus.R

/** The daily goals and the weekly review, each with a page of its own. */
enum class GoalPage(val titleRes: Int) {
    MOVEMENT(R.string.movement_page_title),
    LEARNING(R.string.learning_page_title),
    DEVOTIONAL(R.string.devotional_page_title),
    REVIEW(R.string.review_title);

    companion object {
        private const val EXTRA = "goalPage"

        /** Opens the app, at [page] if there is one. */
        fun intent(context: Context, page: GoalPage?): Intent =
            // The name as text keeps the callers free of UI-layer imports.
            Intent().setClassName(context, "com.infinicada.focuspocus.MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .apply { if (page != null) putExtra(EXTRA, page.name) }

        /** The page an [intent] asks for. Coming back through Recents repeats an old intent, so it asks for none. */
        fun of(intent: Intent): GoalPage? =
            if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null
            else intent.getStringExtra(EXTRA)?.let { name -> entries.find { it.name == name } }
    }
}
