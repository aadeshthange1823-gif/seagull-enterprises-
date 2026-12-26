package com.example.data

enum class AppLang(val label: String) {
    BOTH("EN + मराठी"),
    EN("English"),
    MR("मराठी")
}

object AppLabels {
    fun pick(lang: AppLang, en: String, mr: String): String = when (lang) {
        AppLang.EN -> en
        AppLang.MR -> mr
        AppLang.BOTH -> "$en / $mr"
    }

    fun dashboard(lang: AppLang) = pick(lang, "Dashboard", "डॅशबोर्ड")
    fun customers(lang: AppLang) = pick(lang, "Customers", "ग्राहक")
    fun marketingVisits(lang: AppLang) = pick(lang, "Marketing Visits", "मार्केटिंग भेटी")
    fun attendance(lang: AppLang) = pick(lang, "Attendance", "हजेरी")
    fun enquiries(lang: AppLang) = pick(lang, "Enquiries", "चौकशी")
    fun agreements(lang: AppLang) = pick(lang, "Agreements", "करारपत्रे")
    fun agreementDraft(lang: AppLang) = pick(lang, "Agreement Draft", "करार मसुदा")
    fun payments(lang: AppLang) = pick(lang, "Payments", "पेमेंट्स")
    fun receipts(lang: AppLang) = pick(lang, "Receipts", "पावत्या")
    fun reports(lang: AppLang) = pick(lang, "Reports", "अहवाल")
    fun notifications(lang: AppLang) = pick(lang, "Notifications", "सूचना")
    fun employees(lang: AppLang) = pick(lang, "Employees", "कर्मचारी")
    fun backupRestore(lang: AppLang) = pick(lang, "Backup & Restore", "बॅकअप व रिस्टोअर")
    fun settings(lang: AppLang) = pick(lang, "Settings", "सेटिंग्ज")
    fun todayVisits(lang: AppLang) = pick(lang, "Today's Marketing Visits", "आजच्या मार्केटिंग भेटी")
    fun markIn(lang: AppLang) = pick(lang, "MARK IN", "येण्याची नोंद (IN)")
    fun markOut(lang: AppLang) = pick(lang, "MARK OUT", "जाण्याची नोंद (OUT)")
    fun save(lang: AppLang) = pick(lang, "Save", "जतन करा")
    fun cancel(lang: AppLang) = pick(lang, "Cancel", "रद्द करा")
    fun delete(lang: AppLang) = pick(lang, "Delete", "हटवा")
    fun exportPdf(lang: AppLang) = pick(lang, "Export PDF", "PDF डाउनलोड")
    fun exportExcel(lang: AppLang) = pick(lang, "Export Excel", "Excel डाउनलोड")
    fun print(lang: AppLang) = pick(lang, "Print", "प्रिंट")
}
