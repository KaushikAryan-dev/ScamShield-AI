package com.example.data.util

import com.example.data.model.GovernmentContactResult

/**
 * Baseline curated Indian government & public-service helplines verified against official .gov.in / statutory portals.
 * Never claims unverified numbers as official.
 */
object OfficialGovDirectory {

    val verifiedContacts: List<GovernmentContactResult> = listOf(
        GovernmentContactResult(
            id = "gov_cyber_1930",
            departmentName = "National Cybercrime Reporting Helpline (I4C / MHA)",
            phoneNumber = "1930",
            stateOrJurisdiction = "All India (Central)",
            category = "Cybercrime",
            sourceWebsite = "https://cybercrime.gov.in",
            sourceDomain = "cybercrime.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Ministry of Home Affairs cyber fraud helpline."
        ),
        GovernmentContactResult(
            id = "gov_emergency_112",
            departmentName = "Emergency Response Support System (Police / Fire / Medical)",
            phoneNumber = "112",
            stateOrJurisdiction = "All India (Central)",
            category = "Police & Emergency",
            sourceWebsite = "https://112.gov.in",
            sourceDomain = "112.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official pan-India single emergency response number."
        ),
        GovernmentContactResult(
            id = "gov_police_100",
            departmentName = "Police Control Room (Legacy / State Integration)",
            phoneNumber = "100",
            stateOrJurisdiction = "All India (Central & State)",
            category = "Police & Emergency",
            sourceWebsite = "https://mha.gov.in",
            sourceDomain = "mha.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Ministry of Home Affairs official police emergency line."
        ),
        GovernmentContactResult(
            id = "gov_women_181",
            departmentName = "Women Helpline (NCW / Ministry of Women & Child Development)",
            phoneNumber = "181",
            stateOrJurisdiction = "All India (Central & State)",
            category = "Citizen Safety",
            sourceWebsite = "https://wcd.nic.in",
            sourceDomain = "wcd.nic.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official toll-free helpline for women in distress."
        ),
        GovernmentContactResult(
            id = "gov_child_1098",
            departmentName = "Childline India Emergency Helpline",
            phoneNumber = "1098",
            stateOrJurisdiction = "All India (Central)",
            category = "Citizen Safety",
            sourceWebsite = "https://wcd.nic.in",
            sourceDomain = "wcd.nic.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Ministry of Women & Child Development helpline."
        ),
        GovernmentContactResult(
            id = "gov_rbi_14440",
            departmentName = "RBI Ombudsman / Sachet Financial Fraud Info",
            phoneNumber = "14440",
            stateOrJurisdiction = "All India (Central)",
            category = "Banking & RBI",
            sourceWebsite = "https://cms.rbi.org.in",
            sourceDomain = "rbi.org.in",
            verificationDate = "2026-12-01",
            officialGovDomain = false,
            confidenceNote = "Reserve Bank of India official contact centre helpline (rbi.org.in)."
        ),
        GovernmentContactResult(
            id = "gov_consumer_1915",
            departmentName = "National Consumer Helpline (Dept. of Consumer Affairs)",
            phoneNumber = "1915",
            stateOrJurisdiction = "All India (Central)",
            category = "Consumer & Telecom",
            sourceWebsite = "https://consumerhelpline.gov.in",
            sourceDomain = "consumerhelpline.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Department of Consumer Affairs toll-free helpline."
        ),
        GovernmentContactResult(
            id = "gov_uidai_1947",
            departmentName = "UIDAI Aadhaar Citizen Helpline",
            phoneNumber = "1947",
            stateOrJurisdiction = "All India (Central)",
            category = "Identity & Tax",
            sourceWebsite = "https://uidai.gov.in",
            sourceDomain = "uidai.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Unique Identification Authority of India helpline."
        ),
        GovernmentContactResult(
            id = "gov_railways_139",
            departmentName = "Indian Railways RailMadad & Security Helpline",
            phoneNumber = "139",
            stateOrJurisdiction = "All India (Central)",
            category = "Railways",
            sourceWebsite = "https://railmadad.indianrailways.gov.in",
            sourceDomain = "indianrailways.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official integrated Indian Railways passenger & RPF helpline."
        ),
        GovernmentContactResult(
            id = "gov_power_1912",
            departmentName = "National Electricity Discom Fault & Billing Helpline",
            phoneNumber = "1912",
            stateOrJurisdiction = "All India (State Discoms)",
            category = "Electricity",
            sourceWebsite = "https://powermin.gov.in",
            sourceDomain = "powermin.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Standardized Ministry of Power short-code across state electricity boards."
        ),
        GovernmentContactResult(
            id = "gov_telecom_1909",
            departmentName = "TRAI DND / Unsolicited Commercial Communication Reporting",
            phoneNumber = "1909",
            stateOrJurisdiction = "All India (Central)",
            category = "Consumer & Telecom",
            sourceWebsite = "https://trai.gov.in",
            sourceDomain = "trai.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Telecom Regulatory Authority of India spam reporting code."
        ),
        GovernmentContactResult(
            id = "gov_sbi_1800",
            departmentName = "State Bank of India (SBI) Official Customer Care",
            phoneNumber = "18001234",
            stateOrJurisdiction = "All India (Public Sector Bank)",
            category = "Banking & RBI",
            sourceWebsite = "https://sbi.co.in",
            sourceDomain = "sbi.co.in",
            verificationDate = "2026-12-01",
            officialGovDomain = false,
            confidenceNote = "Official State Bank of India toll-free customer support."
        ),
        GovernmentContactResult(
            id = "gov_incometax_1800",
            departmentName = "Income Tax Department e-Filing Helpline",
            phoneNumber = "18001030025",
            stateOrJurisdiction = "All India (Central)",
            category = "Identity & Tax",
            sourceWebsite = "https://incometax.gov.in",
            sourceDomain = "incometax.gov.in",
            verificationDate = "2026-12-01",
            officialGovDomain = true,
            confidenceNote = "Official Central Board of Direct Taxes (CBDT) helpline."
        )
    )

    fun matchExactNumber(normalizedNumber: String): GovernmentContactResult? {
        val clean = normalizedNumber.removePrefix("+91").trim()
        return verifiedContacts.firstOrNull {
            it.phoneNumber == clean || it.phoneNumber == normalizedNumber
        }
    }

    fun filterLocal(query: String, stateFilter: String): List<GovernmentContactResult> {
        val q = query.trim().lowercase()
        val s = stateFilter.trim().lowercase()
        return verifiedContacts.filter { entry ->
            val matchesQuery = q.isEmpty() ||
                entry.departmentName.lowercase().contains(q) ||
                entry.phoneNumber.contains(q) ||
                entry.category.lowercase().contains(q) ||
                entry.sourceDomain.lowercase().contains(q)
            val matchesState = s.isEmpty() || s == "all india" ||
                entry.stateOrJurisdiction.lowercase().contains(s) ||
                entry.stateOrJurisdiction.lowercase().contains("all india")
            matchesQuery && matchesState
        }
    }
}
