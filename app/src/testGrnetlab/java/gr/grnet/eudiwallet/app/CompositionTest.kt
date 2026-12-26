/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package gr.grnet.eudiwallet.app

import android.app.Application
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.businesslogic.controller.storage.PrefsController
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.controller.WalletCoreLogController
import eu.europa.ec.corelogic.controller.WalletCoreResetController
import eu.europa.ec.corelogic.controller.WalletCoreTransactionLogController
import eu.europa.ec.corelogic.worker.ReIssuanceWorkManager
import eu.europa.ec.corelogic.worker.RevocationWorkManager
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.networklogic.repository.WalletAttestationRepository
import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.storagelogic.dao.DeferredDocumentScheduleDao
import eu.europa.ec.storagelogic.dao.FailedReIssuedDocumentDao
import eu.europa.ec.storagelogic.dao.RevokedDocumentDao
import eu.europa.ec.storagelogic.dao.StatusRefreshFailureDao
import eu.europa.ec.uilogic.config.ConfigUILogic
import gr.grnet.eudiwallet.keyprotection.adapter.config.KeyProtectionWalletCoreConfig
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.wallet.AllWalletsResetController
import gr.grnet.eudiwallet.setup.config.VariantConfigUILogic
import gr.grnet.eudiwallet.setup.interactor.StartGateSplashInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantDashboardInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantSettingsInteractor
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import gr.grnet.eudiwallet.upstream.logging.CauseLoggingWalletCoreLogController
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.annotation.KoinInternalApi
import org.koin.core.context.loadKoinModules
import org.koin.core.context.stopKoin
import org.koin.core.module.Module
import org.koin.core.module.flatten
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import kotlin.reflect.KClass

/**
 * The composition test (A5): starts the wallet's Koin graph as the app does, through upstream's
 * setupKoin with hook H3, and checks what our modules change in it. setupKoin and upstream's
 * module list are internal to assembly-logic, so they are reached by their JVM names; a port
 * that renames them fails here. As in upstream's own graph test, the wallet's Application is
 * replaced by a plain one, and the encrypted preferences, which need the Android Keystore, by
 * an inert stand-in. Our wrappers make upstream's splash, dashboard and settings interactors and its
 * workers from upstream's own bindings; some of those lead to upstream's database (SQLCipher's
 * native library: the documents and history controllers and the workers' DAOs) and to its configuration's
 * preference reads (ConfigLogic, whose binding ours replaces: UpstreamAdapterModuleTest checks
 * that one). The wallet provider's repository leads to the app's web client, which reads the build
 * type from that configuration. Upstream's own graph test (TestKoinGraphResolution) resolves
 * those with an in-memory database and preferences, which this module cannot build (Room is not
 * on its compile classpath), so here they are inert stand-ins: the test resolves our wiring of
 * upstream's pieces, not upstream's graph. Workers are made as WorkManager makes them, through
 * Koin's worker factory, as upstream's graph test does.
 */
@OptIn(KoinInternalApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CompositionTest {
    private lateinit var koin: Koin

    @Before
    fun start() {
        val setupKoin = assembly.getMethod("setupKoin", Application::class.java)
        koin = (setupKoin.invoke(null, RuntimeEnvironment.getApplication()) as KoinApplication).koin
        loadKoinModules(
            module {
                single<PrefsController> { inert() }
                factory<WalletCoreDocumentsController> { inert() }
                single<WalletCoreTransactionLogController> { inert() }
                single<ConfigLogic> { inert() }
                factory<WalletAttestationRepository> { inert() }
                single<RevokedDocumentDao> { inert() }
                single<StatusRefreshFailureDao> { inert() }
                single<FailedReIssuedDocumentDao> { inert() }
                single<DeferredDocumentScheduleDao> { inert() }
            },
        )
    }

    @After
    fun stop() {
        stopKoin()
    }

    @Test
    fun hookH3LoadsOurModulesAfterUpstreams() {
        val config = koin.get<WalletCoreConfig>()
        assertTrue(config is KeyProtectionWalletCoreConfig)
        assertTrue((config as KeyProtectionWalletCoreConfig).inner is ProfileWalletCoreConfig)
        assertTrue(koin.get<WalletCoreLogController>() is CauseLoggingWalletCoreLogController)
        assertTrue(koin.get<WalletCoreResetController>() is AllWalletsResetController)
        assertTrue(koin.get<SplashInteractor>() is StartGateSplashInteractor)
        assertTrue(koin.get<DashboardInteractor>() is VariantDashboardInteractor)
        assertTrue(koin.get<SettingsInteractor>() is VariantSettingsInteractor)
        assertTrue(koin.get<ConfigUILogic>() is VariantConfigUILogic)
    }

    @Test
    fun theGraphHasThisBuildsProfileCatalogue() {
        assertSame(buildProfiles, koin.get<ProfileCatalog>())
    }

    @Test
    fun weReplaceExactlyTheAllowedUpstreamBindings() {
        assertEquals(ALLOWED_REPLACEMENTS, bindings(upstreamModules()) intersect bindings(ourModules()))
    }

    @Test
    fun everyDefinitionOfOursResolves() {
        val elsewhere = setOf(ListenableWorker::class, UPSTREAM_DATABASE)
        definitions(ourModules()).filter { it.primaryType !in elsewhere }.forEach { definition ->
            val instance = koin.get<Any>(definition.primaryType, definition.qualifier)
            assertTrue(
                "${definition.primaryType} resolves to a wrong type",
                definition.primaryType.isInstance(instance),
            )
        }
    }

    /**
     * Every worker of upstream's goes through a binding of ours that knows the profile, so a worker
     * upstream adds fails here until one covers it; under the profile of a first start,
     * WorkManager gets upstream's own worker.
     */
    @Test
    fun workManagerGetsEachUpstreamWorkerThroughABindingOfOurs() {
        val upstreamWorkers = definitions(upstreamModules()).filter { ListenableWorker::class in it.secondaryTypes }
        val ourWorkers = definitions(ourModules()).filter { it.primaryType == ListenableWorker::class }
        assertEquals(upstreamWorkers.map { it.qualifier }.toSet(), ourWorkers.map { it.qualifier }.toSet())

        upstreamWorkers.forEach { upstream ->
            val worker = KoinWorkerFactory().createWorker(
                appContext = RuntimeEnvironment.getApplication(),
                workerClassName = upstream.primaryType.java.name,
                workerParameters = mock<WorkerParameters>(),
            )
            assertTrue("${upstream.primaryType}: got $worker", upstream.primaryType.isInstance(worker))
        }
    }

    private fun ourModules(): List<Module> = GrnetlabContribution().modules

    private fun upstreamModules(): List<Module> =
        (assembly.getMethod("getEudiWalletModules").invoke(null) as List<*>).filterIsInstance<Module>()

    private fun definitions(modules: List<Module>) =
        flatten(modules).flatMap { it.mappings.values }.map { it.beanDefinition }.distinct()

    /** Every type a definition binds, with its qualifier: what a later module would replace. */
    private fun bindings(modules: List<Module>): Set<Pair<KClass<*>, Qualifier?>> =
        definitions(modules).flatMap { definition ->
            (listOf(definition.primaryType) + definition.secondaryTypes).map { it to definition.qualifier }
        }.toSet()

    private companion object {
        val assembly: Class<*> = Class.forName("eu.europa.ec.assemblylogic.di.AssemblyModuleKt")

        /**
         * By name, as Room, its supertype's library, is not on this module's compile classpath.
         * Opening it needs SQLCipher's native library: ProfileDatabaseContextTest checks its file.
         */
        val UPSTREAM_DATABASE: KClass<*> =
            Class.forName("eu.europa.ec.storagelogic.service.DatabaseService").kotlin

        /** The upstream bindings our modules replace on purpose (grnetlab/docs/ARCHITECTURE.md, A5). */
        val ALLOWED_REPLACEMENTS: Set<Pair<KClass<*>, Qualifier?>> = setOf(
            WalletCoreConfig::class to null,
            ConfigLogic::class to null,
            WalletCoreLogController::class to null,
            WalletCoreResetController::class to null,
            UPSTREAM_DATABASE to null,
            RevokedDocumentDao::class to null,
            SplashInteractor::class to null,
            DashboardInteractor::class to null,
            SettingsInteractor::class to null,
            ConfigUILogic::class to null,
            ListenableWorker::class to named<RevocationWorkManager>(),
            ListenableWorker::class to named<ReIssuanceWorkManager>(),
        )

        /**
         * A stand-in whose methods do nothing and return null, false or zero. Suspend methods,
         * such as all of PrefsController's, return null: nothing may call one while the graph starts.
         */
        inline fun <reified T : Any> inert(): T = Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { proxy, method, args ->
            when {
                method.name == "equals" && method.parameterCount == 1 -> proxy === args?.get(0)
                method.name == "hashCode" && method.parameterCount == 0 -> System.identityHashCode(proxy)
                method.name == "toString" && method.parameterCount == 0 -> "inert ${T::class.simpleName}"
                method.returnType.isPrimitive && method.returnType != Void.TYPE ->
                    java.lang.reflect.Array.get(java.lang.reflect.Array.newInstance(method.returnType, 1), 0)
                else -> null
            }
        } as T
    }
}
