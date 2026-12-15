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

// grnetlab: the profile store on the phone, upstream's configurations (wallet and app) under the
// active profile, the profile switch, Wallet Core's log with the causes of its errors, and our
// Koin module for them.
import com.android.build.api.dsl.LibraryExtension

plugins {
    id("project.android.library")
    // Upstream's recipe for the signing library, which ConfigLogic's rqesConfig names; upstream
    // adds it to business-logic as implementation, so it does not pass on to us.
    id("project.rqes.sdk")
    id("grnetlab.adapter")
}

extensions.configure<LibraryExtension>("android") {
    namespace = "gr.grnet.eudiwallet.upstream"
}

dependencies {
    implementation(project(":grnetlab-profile-core"))
    // A profile that replaces trust: trustOnly writes its settings on upstream's configuration.
    implementation(project(":grnetlab-trust-adapter"))
    // Key protection is the outer layer of our WalletCoreConfig binding.
    implementation(project(":grnetlab-key-protection-adapter"))
    implementation(project(":core-logic"))
    // provideWalletCoreConfig's ResourceProvider; core-logic does not pass it on.
    implementation(project(":resources-logic"))
    // provideWalletCoreLogController's LogController; core-logic does not pass it on either.
    implementation(project(":business-logic"))
    // The profile switch checks the session and the PIN as upstream's reset does.
    implementation(project(":authentication-logic"))
    testImplementation(project(":test-logic"))
}
