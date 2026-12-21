package com.jamesjmtaylor.weg2015.utils

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

object Analytics {
    fun saveQuizResults(context: Context, categories: String, score: Int, difficulty: Int) {
        val analytics = FirebaseAnalytics.getInstance(context)
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.CHARACTER, categories)
            putLong(FirebaseAnalytics.Param.SCORE, score.toLong())
            putLong(FirebaseAnalytics.Param.LEVEL, difficulty.toLong())
        }
        analytics.logEvent(FirebaseAnalytics.Event.POST_SCORE, bundle)
    }

    fun saveUserSearch(context: Context, searchQuery: String, resultCount: Int) {
        val analytics = FirebaseAnalytics.getInstance(context)
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.SEARCH_TERM, searchQuery)
            putLong("number_of_results", resultCount.toLong())
        }
        analytics.logEvent(FirebaseAnalytics.Event.SEARCH, bundle)
    }

    fun saveEquipmentView(context: Context, equipmentName: String, category: String) {
        val analytics = FirebaseAnalytics.getInstance(context)
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.ITEM_CATEGORY, category)
            putString(FirebaseAnalytics.Param.ITEM_NAME, equipmentName)
        }
        analytics.logEvent(FirebaseAnalytics.Event.VIEW_ITEM, bundle)
    }

    fun saveTabView(context: Context, tabName: String) {
        val analytics = FirebaseAnalytics.getInstance(context)
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.ITEM_CATEGORY, tabName)
        }
        analytics.logEvent(FirebaseAnalytics.Event.VIEW_ITEM_LIST, bundle)
    }
}
