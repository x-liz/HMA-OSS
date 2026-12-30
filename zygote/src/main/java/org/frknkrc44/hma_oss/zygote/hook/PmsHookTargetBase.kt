package org.frknkrc44.hma_oss.zygote.hook

import com.v7878.unsafe.invoke.EmulatedStackFrame
import icu.nullptr.hidemyapplist.common.Constants
import org.frknkrc44.hma_oss.zygote.service.HookData
import org.frknkrc44.hma_oss.zygote.util.Logcat.logD
import org.frknkrc44.hma_oss.zygote.util.Logcat.logI
import org.frknkrc44.hma_oss.zygote.util.Logcat.logV
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.getArgument
import org.frknkrc44.hma_oss.zygote.util.ZLUtils.setArgument
import java.util.concurrent.atomic.AtomicReference

abstract class PmsHookTargetBase : IFrameworkHook {

    @PublishedApi
    internal val lastFilteredApp: AtomicReference<String?> = AtomicReference(null)

    inline fun applyPackageHiding(
        methodName: String,
        hookData: HookData,
        crossinline findCallingUid: () -> Int?,
        crossinline findTargetApp: () -> String?,
        crossinline findCallingApps: (Int) -> Array<String>?,
        valueForHiding: Any?,
    ) = applyPackageHidingLambda(
        methodName,
        hookData,
        findCallingUid,
        findTargetApp,
        findCallingApps,
    ) { valueForHiding }

    inline fun applyPackageArgumentHiding(
        methodName: String,
        frame: EmulatedStackFrame,
        packageArgumentIndex: Int,
        findCallingUid: () -> Int?,
        findCallingApps: (Int) -> Array<String>?,
    ) {
        val callingUid = findCallingUid()
        if (callingUid == null || callingUid == Constants.UID_SYSTEM) return

        val targetApp = frame.getArgument(packageArgumentIndex) as? String ?: return
        if (isPackageArgumentHidden(callingUid, targetApp, findCallingApps)) {
            frame.setArgument(packageArgumentIndex, Constants.MISSING_PACKAGE_NAME)
        }
    }

    inline fun isPackageArgumentHidden(
        callingUid: Int,
        targetApp: String,
        findCallingApps: (Int) -> Array<String>?,
    ): Boolean {
        val cached = dataHolder.getPackageArgumentHidingCache(callingUid, targetApp)
        return cached ?: run {
            val caller = findCallingApps(callingUid)?.firstOrNull {
                service.shouldHide(it, targetApp)
            }
            if (caller != null) {
                dataHolder.putPackageArgumentHidingCache(callingUid, targetApp, true)
                service.increasePMFilterCount(caller)
            }
            caller != null
        }
    }

    inline fun cachePackageArgumentHidingResult(
        frame: EmulatedStackFrame,
        hookData: HookData,
        packageArgumentIndex: Int,
        findCallingUid: () -> Int?,
    ) = cachePackageArgumentHidingResult(
        frame,
        hookData,
        packageArgumentIndex,
        findCallingUid,
    ) { it == null }

    inline fun cachePackageArgumentHidingResult(
        frame: EmulatedStackFrame,
        hookData: HookData,
        packageArgumentIndex: Int,
        findCallingUid: () -> Int?,
        isResultMissing: (Any?) -> Boolean,
    ) {
        val callingUid = findCallingUid()
        if (callingUid == null || callingUid == Constants.UID_SYSTEM) return

        val targetApp = frame.getArgument(packageArgumentIndex) as? String ?: return
        if (targetApp == Constants.MISSING_PACKAGE_NAME) return

        dataHolder.putPackageArgumentHidingCache(
            callingUid,
            targetApp,
            isResultMissing(hookData.result),
        )
    }

    inline fun isPackageHidden(
        callingUid: Int?,
        targetApp: String?,
        findCallingApps: (Int) -> Array<String>?,
    ): Boolean {
        if (callingUid == null || callingUid == Constants.UID_SYSTEM || targetApp == null) {
            return false
        }

        val cached = dataHolder.shouldHideFromUid(callingUid, targetApp)
        if (cached != null) return cached

        val callingApps = findCallingApps(callingUid)
        val caller = callingApps?.firstOrNull { service.shouldHide(it, targetApp) }
        val cacheCaller = caller ?: callingApps?.firstOrNull()
        if (cacheCaller != null) {
            dataHolder.putShouldHideUidCache(
                callingUid,
                cacheCaller,
                targetApp,
                shouldHide = caller != null,
            )
        }

        return caller != null
    }

    inline fun applyPackageHidingResult(
        hookData: HookData,
        findCallingUid: () -> Int?,
        findTargetApp: () -> String?,
        findCallingApps: (Int) -> Array<String>?,
    ) {
        val hidden = isPackageHidden(
            findCallingUid(),
            findTargetApp(),
            findCallingApps,
        )
        hookData.result = hookData.result == true || hidden
    }

    inline fun applyPackageHidingLambda(
        methodName: String,
        hookData: HookData,
        findCallingUid: () -> Int?,
        findTargetApp: () -> String?,
        findCallingApps: (Int) -> Array<String>?,
        generateValueForHiding: () -> Any?,
    ) {
        val callingUid = findCallingUid()
        if (callingUid == null || callingUid == Constants.UID_SYSTEM) return

        val targetApp = findTargetApp() ?: return
        logV(TAG) { "@$methodName incoming query: $callingUid => $targetApp" }
        if (dataHolder.shouldHideFromUid(callingUid, targetApp) == true) {
            hookData.result = generateValueForHiding()
            service.increasePMFilterCount(callingUid)
            logD(TAG) { "@$methodName caller cache: $callingUid, target: $targetApp" }
            return
        }
        val callingApps = findCallingApps(callingUid)
        val caller = callingApps?.firstOrNull { service.shouldHide(it, targetApp) }
        if (caller != null) {
            logD(TAG) { "@$methodName caller: $callingUid $caller, target: $targetApp" }
            hookData.result = generateValueForHiding()
            val last = lastFilteredApp.getAndSet(caller)
            if (last != caller) logI(TAG) { "@$methodName: query from $caller" }
            dataHolder.putShouldHideUidCache(callingUid, caller, targetApp)
            service.increasePMFilterCount(caller)
        }
    }
}
