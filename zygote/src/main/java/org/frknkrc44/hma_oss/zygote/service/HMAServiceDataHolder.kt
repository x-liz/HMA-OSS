package org.frknkrc44.hma_oss.zygote.service

import icu.nullptr.hidemyapplist.common.CollectionUtils.removeIfWithCount
import icu.nullptr.hidemyapplist.common.FilterHolder
import icu.nullptr.hidemyapplist.common.PresetCache
import icu.nullptr.hidemyapplist.common.RiskyPackageUtils
import java.util.concurrent.ConcurrentHashMap

class UidHidingSnapshot internal constructor(
    private val hiddenByCallerUid: Map<Int, LongArray>,
    private val fakeUidByUserId: Map<Int, Int>,
) {
    companion object {
        internal const val PER_USER_RANGE = 100_000
        internal const val FIRST_APPLICATION_UID = 10_000
        internal const val LAST_APPLICATION_UID = 19_999
        internal const val BITMAP_WORDS = (PER_USER_RANGE + 63) ushr 6

        val EMPTY = UidHidingSnapshot(emptyMap(), emptyMap())
    }

    val isEmpty: Boolean get() = hiddenByCallerUid.isEmpty()

    fun getReplacementUid(callingUid: Int, targetUid: Int): Int? {
        val callingUserId = callingUid / PER_USER_RANGE
        if (callingUserId != targetUid / PER_USER_RANGE) return null

        val bitmap = hiddenByCallerUid[callingUid] ?: return null
        val appId = targetUid % PER_USER_RANGE
        val wordIndex = appId ushr 6
        if (wordIndex >= bitmap.size) return null

        val mask = 1L shl (appId and 63)
        if ((bitmap[wordIndex] and mask) == 0L) return null

        return fakeUidByUserId[callingUserId]
    }
}

class HMAServiceDataHolder {
    companion object {
        private const val MAX_NEGATIVE_UID_CACHE_ENTRIES = 256
        private const val MAX_ARGUMENT_CACHE_ENTRIES = 512
    }

    private val filterCountLock = Any()

    private data class UidEntry(
        val caller: String,
        val queries: MutableMap<String, Boolean> = ConcurrentHashMap(),
    )

    private val uidHideCache = ConcurrentHashMap<Int, UidEntry>()

    private val uidArgumentCache = ConcurrentHashMap<Int, ConcurrentHashMap<String, Boolean>>()

    private val uidPackagesCache = ConcurrentHashMap<Int, Array<String>>()

    @Volatile
    private var uidHidingSnapshot = UidHidingSnapshot.EMPTY

    @Volatile
    var presetCache = PresetCache()
        internal set

    @Volatile
    var filterHolder = FilterHolder()
        internal set

    fun getUidHidingSnapshot() = uidHidingSnapshot

    fun setUidHidingSnapshot(snapshot: UidHidingSnapshot) {
        uidHidingSnapshot = snapshot
    }

    fun addIntoPresetCache(preset: String, packageName: String): Boolean {
        var returnedValue = false

        returnedValue = returnedValue or (presetCache.cache[preset]?.add(packageName) ?: false)
        if (RiskyPackageUtils.instance.appHasGMSConnection(packageName, true)) {
            returnedValue = returnedValue or presetCache.riskyPackageCache.add(packageName)
        }

        return returnedValue
    }

    fun removeFromPresetCache(preset: String, packageName: String): Boolean {
        var returnedValue = false

        returnedValue = returnedValue or (presetCache.cache[preset]?.remove(packageName) ?: false)
        returnedValue = returnedValue or presetCache.riskyPackageCache.remove(packageName)

        return returnedValue
    }

    fun findCallerByUid(uid: Int) = uidHideCache[uid]?.caller

    fun shouldHideFromUid(uid: Int, query: String?): Boolean? {
        if (query == null) return null

        return uidHideCache[uid]?.queries?.get(query)
    }

    fun putShouldHideUidCache(
        uid: Int,
        caller: String,
        query: String,
        shouldHide: Boolean = true,
    ) {
        val entry = uidHideCache.computeIfAbsent(uid) { UidEntry(caller) }
        if (!shouldHide && entry.queries.size >= MAX_NEGATIVE_UID_CACHE_ENTRIES) return

        entry.queries[query] = shouldHide
    }

    fun getPackageArgumentHidingCache(uid: Int, query: String): Boolean? =
        uidArgumentCache[uid]?.get(query)

    fun putPackageArgumentHidingCache(uid: Int, query: String, shouldHide: Boolean) {
        val cache = uidArgumentCache.computeIfAbsent(uid) { ConcurrentHashMap() }
        if (cache.size >= MAX_ARGUMENT_CACHE_ENTRIES && !cache.containsKey(query)) {
            cache.clear()
        }
        cache[query] = shouldHide
    }

    fun clearUidCache() {
        uidHideCache.clear()
        uidArgumentCache.clear()
        uidPackagesCache.clear()
    }

    fun increaseFilterCount(
        uid: Int?,
        amount: Int = 1,
        filterType: FilterHolder.FilterType,
        writeFilterCount: () -> Unit,
    ) {
        if (uid == null || amount < 1) return

        val caller = findCallerByUid(uid) ?: return

        return increaseFilterCount(caller, amount, filterType, writeFilterCount)
    }

    fun increaseFilterCount(
        caller: String?,
        amount: Int = 1,
        filterType: FilterHolder.FilterType,
        writeFilterCount: () -> Unit,
    ) {
        if (caller == null || amount < 1) return

        val shouldWrite = synchronized(filterCountLock) {
            val totalBefore = filterHolder.totalCount

            if (!filterHolder.filterCounts.containsKey(caller)) {
                filterHolder.filterCounts[caller] = FilterHolder.FilterCount()
            }

            val filterCount = filterHolder.filterCounts[caller]!!
            when (filterType) {
                FilterHolder.FilterType.PACKAGE_MANAGER -> filterCount.packageManagerCount += amount
                FilterHolder.FilterType.ACTIVITY_LAUNCH -> filterCount.activityLaunchCount += amount
                FilterHolder.FilterType.INSTALLER -> filterCount.installerCount += amount
                FilterHolder.FilterType.SETTINGS -> filterCount.settingsCount += amount
                FilterHolder.FilterType.OTHERS -> filterCount.othersCount += amount
            }

            filterHolder.totalCount / 100 > totalBefore / 100
        }

        if (shouldWrite) writeFilterCount()
    }

    val totalFilterCount get() = synchronized(filterCountLock) { filterHolder.totalCount }

    fun removeFilterCountsNotIn(keys: Collection<String>) = synchronized(filterCountLock) {
        filterHolder.filterCounts.removeIfWithCount { key, _ -> !keys.contains(key) }
    }

    fun clearFilterCounts() = synchronized(filterCountLock) {
        filterHolder.filterCounts.clear()
    }

    fun getDetailedFilterStats() = synchronized(filterCountLock) {
        filterHolder.toString()
    }

    fun getOrPutUidPackageCache(uid: Int, onRequest: () -> Array<String>?): Array<String> {
        val cache = uidPackagesCache[uid]
        if (cache != null) return cache

        val req = onRequest()
        if (req.isNullOrEmpty()) return arrayOf()

        uidPackagesCache[uid] = req
        return req
    }

    fun removeUidFromPackageCache(packageName: String) =
        uidPackagesCache.removeIfWithCount { _, packages -> packageName in packages }
}
