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

package gr.grnet.eudiwallet.webuild

import gr.grnet.eudiwallet.trust.CaCertificate

/**
 * The CAs on WE BUILD's list of providers of registration certificates:
 * `https://tl-api.dev.idunion.info/api/v1/DblnEVuf/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val REGISTRATION_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "WE BUILD's CA (registration certificate list)",
        sha256 = "2B:EB:18:E5:EB:54:1A:EE:50:70:CD:2F:08:CA:A4:D7:EB:0B:2E:B5:D7:70:7C:3F:3D:F8:F8:48:AD:83:89:E1",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDfjCCAySgAwIBAgIQRAL20BMQkFskig+t5XJgmDAKBggqhkjOPQQDAjCByzEL
            MAkGA1UEBhMCTkwxDzANBgNVBAgTBkhlc3NlbjEPMA0GA1UEBxMGTGFuZ2VuMRcw
            FQYDVQQJEw5SaGVpbnN0cmFzc2UgNTEOMAwGA1UEERMFNjMyMjUxQTA/BgNVBAoT
            OFdFQlVJTEQgLSBXUCA0IC0gR3JvdXAgNSAtIFRydXN0IFJlZ2lzdHJ5IEluZnJh
            c3RydWN0dXJlMS4wLAYDVQQDEyVodHRwczovL3dlYnVpbGQtY29uc29ydGl1bS5n
            aXRodWIuaW8vMB4XDTI2MDkxNDE0MDczNVoXDTI5MDMxOTIzNTk1OVowgcsxCzAJ
            BgNVBAYTAk5MMQ8wDQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEXMBUG
            A1UECRMOUmhlaW5zdHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MUEwPwYDVQQKEzhX
            RUJVSUxEIC0gV1AgNCAtIEdyb3VwIDUgLSBUcnVzdCBSZWdpc3RyeSBJbmZyYXN0
            cnVjdHVyZTEuMCwGA1UEAxMlaHR0cHM6Ly93ZWJ1aWxkLWNvbnNvcnRpdW0uZ2l0
            aHViLmlvLzBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABMdSOu3aq4Q7RYMAYTMx
            f2rkuqR2HMNXBmMaKagXqwWPB3a0EicH0KFACmqT1mvfGInOb62B+MPT83nGkMN2
            yoSjgecwgeQwDgYDVR0PAQH/BAQDAgGGMBEGA1UdJQQKMAgGBgQAkTcDADAPBgNV
            HRMBAf8EBTADAQH/MB0GA1UdDgQWBBRp9jiDJg2JDnzX4ZKv3waZ6LYAVjAfBgNV
            HSMEGDAWgBRp9jiDJg2JDnzX4ZKv3waZ6LYAVjBuBgNVHREEZzBlgQ9pbmZvQGlk
            dW5pb24uZXWGUmh0dHBzOi8vYXBpLndhbGxldC5pZHVuaW9uLmluZm8vYXBpL3Yx
            L2lzc3Vlci8wMWEwYTAzZS00NWFkLTdjMjQtOTM5OS05M2Y0Y2E3MzEyNjkwCgYI
            KoZIzj0EAwIDSAAwRQIhAKlIRTuWT+K1SU2hA0w5PCDDhgsbyWrAt6J1gvcOcxsH
            AiAwrUu7Q8mZxYlhUZ72F4vfj6wRMI5qxY7TFJiWS50z0w==
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "Moldova's Wallet Staging Registration CA (registration certificate list)",
        sha256 = "75:ED:A5:FB:E9:0D:E3:BC:61:0F:2B:78:B3:6B:64:D7:69:9B:45:A9:5A:FB:E8:34:C2:33:20:39:DF:CB:6B:5D",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDYDCCAwagAwIBAgIUKYU9yE8ievLUFuwmh368n5YhcIUwCgYIKoZIzj0EAwIw
            STELMAkGA1UEBhMCTUQxHDAaBgNVBAoME2UtR292ZXJuYW5jZSBBZ2VuY3kxHDAa
            BgNVBAMME1dhbGxldCBTdGFnaW5nIFJvb3QwHhcNMjYxMTE3MTEyODU0WhcNNDEx
            MTEzMTEyODUzWjBUMQswCQYDVQQGEwJNRDEcMBoGA1UECgwTZS1Hb3Zlcm5hbmNl
            IEFnZW5jeTEnMCUGA1UEAwweV2FsbGV0IFN0YWdpbmcgUmVnaXN0cmF0aW9uIENB
            MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEAfXxJrkitowv8OMiKhsQnAf1rmql
            2YRy09nGC3u382dc191GZU444bCtGHKD7QrQ8T9MPtURDWJRgOAQ3XMgUKOCAb8w
            ggG7MBIGA1UdEwEB/wQIMAYBAf8CAQAwHwYDVR0jBBgwFoAUFPKaynaNgMuOL+67
            rBrRXaHNwmAwgcoGCCsGAQUFBwEBBIG9MIG6MGgGCCsGAQUFBzAChlxodHRwOi8v
            ZWdvdi1zdGFnaW5nLXBraS5nZXJtYW55d2VzdGNlbnRyYWwuY2xvdWRhcHAuYXp1
            cmUuY29tL2NlcnRzL1dhbGxldFN0YWdpbmdSb290LUcxLmNydDBOBggrBgEFBQcw
            AYZCaHR0cDovL2Vnb3Ytc3RhZ2luZy1wa2kuZ2VybWFueXdlc3RjZW50cmFsLmNs
            b3VkYXBwLmF6dXJlLmNvbS9vY3NwMGwGA1UdHwRlMGMwYaBfoF2GW2h0dHA6Ly9l
            Z292LXN0YWdpbmctcGtpLmdlcm1hbnl3ZXN0Y2VudHJhbC5jbG91ZGFwcC5henVy
            ZS5jb20vY3Jscy9XYWxsZXRTdGFnaW5nUm9vdC1HMS5jcmwwHQYDVR0OBBYEFKLS
            r6Va6p4l3aH9qjHl4HJZkjLyMBoGA1UdEAQTMBGBDzIwMzMxMTE1MTEzNDU0WjAO
            BgNVHQ8BAf8EBAMCAQYwCgYIKoZIzj0EAwIDSAAwRQIhAIKxacyXAO+BvX+ZZzo9
            eO+ny2j8XIEDyWEC7hHsdgtcAiAirxZ4St+VzHrTBNiuBsPiiKIg0QIlPgTeHGAC
            EdTNrg==
            -----END CERTIFICATE-----
        """,
    ),
)
