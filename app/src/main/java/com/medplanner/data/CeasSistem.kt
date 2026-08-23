package com.medplanner.data

import com.medplanner.domain.Ceas
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

class CeasSistem @Inject constructor() : Ceas {
    override fun acum(): Instant = Instant.now()
    override fun zona(): ZoneId = ZoneId.systemDefault()
}
