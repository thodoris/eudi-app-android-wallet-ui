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

package gr.grnet.eudiwallet.notices.adapter.di

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.controller.WalletResetStatus
import eu.europa.ec.eudi.wallet.document.IssuedDocument
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import eu.europa.ec.storagelogic.dao.RevokedDocumentDao
import eu.europa.ec.storagelogic.model.RevocationStatus
import eu.europa.ec.storagelogic.model.RevokedDocument
import eu.europa.ec.storagelogic.service.DatabaseService
import gr.grnet.eudiwallet.notices.adapter.NoticesState
import gr.grnet.eudiwallet.notices.adapter.NoticesSwitch
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyBlocking
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The app's composition test puts a stand-in over this DAO, so its real wiring is checked here. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "en")
class NoticesAdapterModuleTest {
    private val application = RuntimeEnvironment.getApplication()
    private val upstreams = mock<RevokedDocumentDao>()
    private val database = mock<DatabaseService> { on { revokedDocumentDao() } doReturn upstreams }
    private val document = mock<IssuedDocument> { on { name } doReturn "PID" }

    /** One for each time it is asked for, as upstream's factory makes them. */
    private var controllersMade = 0

    private val app = koinApplication {
        androidContext(application)
        modules(
            module {
                single<RevokedDocumentDao> { error("upstream's own binding is replaced") }
                single<DatabaseService> { database }
                single { WalletResetStatus() }
                single<ActiveProfile> { ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO) }
                factory<LogController> { mock() }
                factory<ResourceProvider> { ResourceProviderImpl(application) }
                factory<WalletCoreDocumentsController> {
                    controllersMade++
                    mock { on { getDocumentById("one") } doReturn document }
                }
            },
            noticesAdapterModule,
        )
    }

    @After
    fun close() = app.close()

    @Test
    fun `a record in the open profile's database is told with the document's and the profile's names`() = runTest {
        shadowOf(application).grantPermissions("android.permission.POST_NOTIFICATIONS")
        val record = RevokedDocument("one", RevocationStatus.INVALID)

        app.koin.get<RevokedDocumentDao>().store(record)

        verifyBlocking(upstreams) { store(record) }
        val notification = application.getSystemService(NotificationManager::class.java)
            .activeNotifications.single().notification
        assertEquals("PID", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("Upstream demo", notification.extras.getCharSequence(Notification.EXTRA_SUB_TEXT).toString())
    }

    /** A kept controller stays with the wallet it opened first. */
    @Test
    fun `the documents are asked anew at each change`() = runTest {
        val dao = app.koin.get<RevokedDocumentDao>()
        assertEquals(0, controllersMade)

        dao.delete("one")
        dao.delete("one")

        assertEquals(2, controllersMade)
    }

    @Test
    fun `the switch reads this phone`() {
        assertEquals(NoticesState.NOT_ALLOWED, app.koin.get<NoticesSwitch>().read())
    }
}
