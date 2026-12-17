package org.oxygen.accounts

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object AccountExecutor {

    private val executor: ExecutorService = Executors.newCachedThreadPool { runnable ->
        Thread(runnable, "Oxygen-Accounts").apply { isDaemon = true }
    }

    fun execute(task: Runnable) {
        executor.execute(task)
    }
}
