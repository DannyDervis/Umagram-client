@file:JvmName("CusConfig")

package com.cusclient

import com.exteragram.messenger.config.BooleanPref
import com.exteragram.messenger.config.IntegerPref
import com.exteragram.messenger.config.StringPref

// Издание: true только в приватной версии. edition.py выставляет false для публичной сборки
// (приватные функции тогда выключены насовсем и скрыты из настроек).
const val PLUS = false


// Сохранение
var saveDeleted by BooleanPref(true, "cus_save_deleted")
var saveEdits by BooleanPref(true, "cus_save_edits")
var onlineLog by BooleanPref(true, "cus_online_log")

// Уведомления
var quietHours by BooleanPref(false, "cus_quiet")
var quietFrom by IntegerPref(23 * 60, "cus_quiet_from")
var quietTo by IntegerPref(8 * 60, "cus_quiet_to")

// Оформление Umagramm
var headerChibi by StringPref("", "cus_header_chibi")
var headerChibi2 by StringPref("", "cus_header_chibi2")
var headerChibi3 by StringPref("", "cus_header_chibi3")
var chibiBig by BooleanPref(false, "cus_chibi_big")
var appFont by IntegerPref(0, "cus_app_font")
var customFontName by StringPref("", "cus_font_name")
