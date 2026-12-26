package com.elec.ledger.model

import java.util.UUID

data class LedgerEntry(
    val id: String = UUID.randomUUID().toString(),
    val dateText: String,
    val description: String,
    val workCost: Double,      // تكلفة العمل (له)
    val withdrawn: Double      // المبلغ المسحوب (عليه)
)

data class ClientJob(
    val id: String = UUID.randomUUID().toString(),
    val clientName: String,
    val jobType: String,
    val phone: String = "",
    val address: String = "",
    val currency: String = "ريال",
    val entries: MutableList<LedgerEntry> = mutableListOf()
)
