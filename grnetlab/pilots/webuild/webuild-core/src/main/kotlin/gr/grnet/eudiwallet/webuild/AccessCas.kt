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
 * The CAs on WE BUILD's list of providers of access certificates:
 * `https://tl-api.dev.idunion.info/api/v1/JZbSJAnT/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val ACCESS_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "WE BUILD's CA (access certificate list)",
        sha256 = "6F:C8:F6:21:F6:92:5C:43:BE:AB:D8:01:99:C6:DB:0F:42:E6:98:39:95:E9:8E:18:21:88:D5:F5:48:16:37:A5",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDfzCCAySgAwIBAgIQODgnLOgtVKlwCmQ4XVbfSTAKBggqhkjOPQQDAjCByzEL
            MAkGA1UEBhMCTkwxDzANBgNVBAgTBkhlc3NlbjEPMA0GA1UEBxMGTGFuZ2VuMRcw
            FQYDVQQJEw5SaGVpbnN0cmFzc2UgNTEOMAwGA1UEERMFNjMyMjUxQTA/BgNVBAoT
            OFdFQlVJTEQgLSBXUCA0IC0gR3JvdXAgNSAtIFRydXN0IFJlZ2lzdHJ5IEluZnJh
            c3RydWN0dXJlMS4wLAYDVQQDEyVodHRwczovL3dlYnVpbGQtY29uc29ydGl1bS5n
            aXRodWIuaW8vMB4XDTI2MDkxNDE0MDU1OFoXDTI5MDMxOTIzNTk1OVowgcsxCzAJ
            BgNVBAYTAk5MMQ8wDQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEXMBUG
            A1UECRMOUmhlaW5zdHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MUEwPwYDVQQKEzhX
            RUJVSUxEIC0gV1AgNCAtIEdyb3VwIDUgLSBUcnVzdCBSZWdpc3RyeSBJbmZyYXN0
            cnVjdHVyZTEuMCwGA1UEAxMlaHR0cHM6Ly93ZWJ1aWxkLWNvbnNvcnRpdW0uZ2l0
            aHViLmlvLzBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABNDCTBZpKWrPgcnRHjXZ
            2lrM2CSQxdc36/TUPAhAR5kzKZMKGuPqMPgFvaZ2hRVqQCk6mgodxNs4UHy9Y40H
            rD+jgecwgeQwDgYDVR0PAQH/BAQDAgGGMBEGA1UdJQQKMAgGBgQAkTcDADAPBgNV
            HRMBAf8EBTADAQH/MB0GA1UdDgQWBBRTD+3/ptjVD1QDfEEFIi5S31WIQTAfBgNV
            HSMEGDAWgBRTD+3/ptjVD1QDfEEFIi5S31WIQTBuBgNVHREEZzBlgQ9pbmZvQGlk
            dW5pb24uZXWGUmh0dHBzOi8vYXBpLndhbGxldC5pZHVuaW9uLmluZm8vYXBpL3Yx
            L2lzc3Vlci8wMWEwYTAzYy1kMDU0LTdlNGMtOTk2OS00NzNhOWYyODdhNzYwCgYI
            KoZIzj0EAwIDSQAwRgIhALQYYUfs4oF13kKUh2wLq0PVvp1yDQs7XegFp2/B9h5d
            AiEA5l3GFqovw7XF6IS1ckJvzulZNJuoYxpJBEF71qd60Bo=
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "EUDI Sandbox Issuing CA - G1 (access certificate list)",
        sha256 = "4E:55:2D:30:60:97:E9:7B:D0:AD:30:38:D6:A3:86:1C:DB:C3:73:C0:E6:48:38:BA:7E:D7:75:37:8C:54:CB:A0",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIHODCCBSCgAwIBAgIUQF/r2XwscErGKxpfksTtg3Fw0EcwDQYJKoZIhvcNAQEN
            BQAwdTELMAkGA1UEBhMCR0IxDTALBgNVBAoTBEVVREkxMzAxBgNVBAsTKkVVIERp
            Z2l0YWwgSWRlbnRpdHkgV2FsbGV0IFRydXN0IEZyYW1ld29yazEiMCAGA1UEAxMZ
            RVVESSBTYW5kYm94IFJvb3QgQ0EgLSBHMTAeFw0yNjAzMzAxMzM4MDBaFw0zNjAz
            MjcxMzM4MDBaMHgxCzAJBgNVBAYTAkdCMQ0wCwYDVQQKEwRFVURJMTMwMQYDVQQL
            EypFVSBEaWdpdGFsIElkZW50aXR5IFdhbGxldCBUcnVzdCBGcmFtZXdvcmsxJTAj
            BgNVBAMTHEVVREkgU2FuZGJveCBJc3N1aW5nIENBIC0gRzEwggEiMA0GCSqGSIb3
            DQEBAQUAA4IBDwAwggEKAoIBAQCvvsLI+mXvsnyRqmgtgpCZgwfou11WkgxtOzHW
            H7lJNcVnukfXYZyHaav3tdxPzoBJV/hoD3wYtVmnanoNKqCzvntoUTA/0Wwb+Nuu
            GOKn1KET/PpIaXivwrM3C1EGJt/JfjQhPxKAEsfYFKh6/9R9Qf6jeuwgH1vIjSA6
            OwyQngE5OWsqJzueki52TbJBtqe0W6g88xW6FO2xBqijek/o5NdEjgnItc5+7pCi
            at7+wIWoMGh8mBr3x5V4s63fK/yk9ETTNUkoJdR7uzBRKmzEtdXvR2XXShMyZI4i
            5YYIs0NXHJWqpOmHqshMgKm+F5Thfo0+sy5gdrcMrrSq26/7AgMBAAGjggK7MIIC
            tzAOBgNVHQ8BAf8EBAMCAQYwEgYDVR0TAQH/BAgwBgEB/wIBADAdBgNVHQ4EFgQU
            2oI8+li2ti1MKwOt7FMFFa3uAJQwHwYDVR0jBBgwFoAUnQIZYJE9Ibg5jGQiDMJZ
            /FFWfrIwQwYIKwYBBQUHAQEENzA1MDMGCCsGAQUFBzABhidodHRwOi8vb2NzcC5w
            a2kuc2FuZGJveC5ldWRpLnJhaWRpYW0uaW8wQAYDVR0fBDkwNzA1oDOgMYYvaHR0
            cDovL2NybC5wa2kuc2FuZGJveC5ldWRpLnJhaWRpYW0uaW8vcm9vdC5jcmwwggHI
            BgNVHSAEggG/MIIBuzCCAbcGCysGAQQBg7oveQECMIIBpjCCAV4GCCsGAQUFBwIC
            MIIBUAyCAUxUaGlzIENlcnRpZmljYXRlIGlzIHNvbGVseSBmb3IgdXNlIHdpdGgg
            RVUgRGlnaXRhbCBJZGVudGl0eSBXYWxsZXQgYW5kIG90aGVyIHBhcnRpY2lwYXRp
            bmcgb3JnYW5pc2F0aW9ucyB1c2luZyBFVSBEaWdpdGFsIElkZW50aXR5IFdhbGxl
            dCBzZXJ2aWNlcywgYXMgcHJvdmlkZWQgYnkgdGhlIGJ1c2luZXNzIGZyb20gdGlt
            ZSB0byB0aW1lLiBJdHMgcmVjZWlwdCwgcG9zc2Vzc2lvbiBvciB1c2UgY29uc3Rp
            dHV0ZXMgYWNjZXB0YW5jZSBvZiB0aGUgRVUgRGlnaXRhbCBJZGVudGl0eSBXYWxs
            ZXQgQ2VydGlmaWNhdGUgUG9saWN5IGFuZCByZWxhdGVkIGRvY3VtZW50cyB0aGVy
            ZWluLjBCBggrBgEFBQcCARY2aHR0cDovL3JlcG9zaXRvcnkucGtpLnNhbmRib3gu
            ZXVkaS5yYWlkaWFtLmlvL3BvbGljaWVzMA0GCSqGSIb3DQEBDQUAA4ICAQBIE7/n
            2CJLX7NXaDtmWvYbtekuiCi8uEms9TsTPrnc8h9jgMzcg3KZpR+jgqnn19jiuS2D
            /5AqIJ1ez1HDzdwv7OB2mOH620eHbxZDu6rTiGkzLS6VDKkRaur9Ei17ZJ12gtXd
            WuQLRGdxWa7HA7v2z1HQ6iuDEG6eFtxkXpGiqzbLF/dvCeVZEMIUyL42QdDI1hnR
            OZJWo0E65KAxT5jbJE1LfhSF1IRYoT6F8mUToqwFz5fuRwhdKjUPOnQ6BWPnZr7h
            uQTxPqxBeGATh38Wx44G6sgq/5KT/5N9A5JcPkPNl4IZ+09B9mYr2ww9GzhBry4X
            hpiz5utR+2auWZ4NiT+ghxqE1TBOBxBeGEEu8dPggqXcrhVJNJ1r16JhjyYKPZR4
            DSJTCgiJrAgB2vpawSR5YKU/5YMELl+S7O5PZlB5Wcjayhk41dThTIjJk4s/UD17
            C/05Ja1B1g0Pm+AF4e1DctB7azj5lK2EC4pHUqGCgm++LgLrtVuyZtk/a6UFAvfl
            /NICrT4jsuLJyrh/55leJj2N0jcNk5Igq4E3mkqIGFWUO4ABARHQumwxLFxn2IHS
            uBfdH/4Fp1LyMns5TWoZOc4x3J/2936vas4iZPQDXZFU8b7Kia40hwLRQX+m5iZR
            OJmKB8ocCvNXBVxt+L23wjq0BxWRS5I7Emi+sg==
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "Moldova's Wallet Staging Access CA (access certificate list)",
        sha256 = "FD:03:E3:AB:9B:4C:B0:63:12:90:5D:69:51:7E:22:73:2A:D1:C8:9E:15:CA:B8:B3:83:03:4F:84:A2:3A:45:3D",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDeDCCAx6gAwIBAgIUJjR/pPMbJm6bQbr7iVnvpiASBt0wCgYIKoZIzj0EAwIw
            STELMAkGA1UEBhMCTUQxHDAaBgNVBAoME2UtR292ZXJuYW5jZSBBZ2VuY3kxHDAa
            BgNVBAMME1dhbGxldCBTdGFnaW5nIFJvb3QwHhcNMjYxMjEwMTcyMDE2WhcNNDEx
            MjA2MTcyMDE1WjBsMQswCQYDVQQGEwJNRDEcMBoGA1UECgwTZS1Hb3Zlcm5hbmNl
            IEFnZW5jeTEcMBoGA1UEYQwTTlRSTUQtMTAxMDYwMDAzNDIwMzEhMB8GA1UEAwwY
            V2FsbGV0IFN0YWdpbmcgQWNjZXNzIENBMFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcD
            QgAEqH4O+WIs8GsSw2p/d40OoeNE9blWsE7y5k+uyup/CqHs58B095jCpRxVFKfx
            jkFYQ5XrLhTUJ5AjX52soi3kX6OCAb8wggG7MBIGA1UdEwEB/wQIMAYBAf8CAQAw
            HwYDVR0jBBgwFoAUFPKaynaNgMuOL+67rBrRXaHNwmAwgcoGCCsGAQUFBwEBBIG9
            MIG6MGgGCCsGAQUFBzAChlxodHRwOi8vZWdvdi1zdGFnaW5nLXBraS5nZXJtYW55
            d2VzdGNlbnRyYWwuY2xvdWRhcHAuYXp1cmUuY29tL2NlcnRzL1dhbGxldFN0YWdp
            bmdSb290LUcxLmNydDBOBggrBgEFBQcwAYZCaHR0cDovL2Vnb3Ytc3RhZ2luZy1w
            a2kuZ2VybWFueXdlc3RjZW50cmFsLmNsb3VkYXBwLmF6dXJlLmNvbS9vY3NwMGwG
            A1UdHwRlMGMwYaBfoF2GW2h0dHA6Ly9lZ292LXN0YWdpbmctcGtpLmdlcm1hbnl3
            ZXN0Y2VudHJhbC5jbG91ZGFwcC5henVyZS5jb20vY3Jscy9XYWxsZXRTdGFnaW5n
            Um9vdC1HMS5jcmwwHQYDVR0OBBYEFNPb+c9Bp1Yby1ajDi1MV2Gs5S91MBoGA1Ud
            EAQTMBGBDzIwMzMxMjA4MTcyNjE2WjAOBgNVHQ8BAf8EBAMCAQYwCgYIKoZIzj0E
            AwIDSAAwRQIgZ8XZDekgzpgQIyQiydj2up7jU3pCC0jiaMuoWcY2FoECIQDoCbH7
            SSZ8AWOC6BthkqsALSY1+Lz4vutpdODaRltqRA==
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "iGrant Technologies AB Access CA (access certificate list)",
        sha256 = "59:BE:DF:A1:3E:C1:E7:13:5C:6D:AD:AA:BC:13:A5:D8:75:C2:78:2B:4A:DE:86:C8:4F:D6:91:E5:59:C7:74:B9",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIICVTCCAfqgAwIBAgIUYycF1+ypMxmhvgahwcVZx0F1CAQwCgYIKoZIzj0EAwIw
            djELMAkGA1UEBhMCU0UxHzAdBgNVBAoMFmlHcmFudCBUZWNobm9sb2dpZXMgQUIx
            GzAZBgNVBGEMElZBVFNFLTU1OTEzMzI3MjAwMTEpMCcGA1UEAwwgaUdyYW50IFRl
            Y2hub2xvZ2llcyBBQiBBY2Nlc3MgQ0EwHhcNMjYxMjA0MDk1NDQyWhcNMzYxMjAx
            MDk1NDQyWjB2MQswCQYDVQQGEwJTRTEfMB0GA1UECgwWaUdyYW50IFRlY2hub2xv
            Z2llcyBBQjEbMBkGA1UEYQwSVkFUU0UtNTU5MTMzMjcyMDAxMSkwJwYDVQQDDCBp
            R3JhbnQgVGVjaG5vbG9naWVzIEFCIEFjY2VzcyBDQTBZMBMGByqGSM49AgEGCCqG
            SM49AwEHA0IABFRFa2YuLKjGXyzu777/qCK7b1SJkTOneazdKVkVbSxyUcfsF35R
            EK46Z/8UKkbifCQi39l5SpO9ovp0ttDRqoOjZjBkMB8GA1UdIwQYMBaAFJxtI6hO
            sH1ashTmlDQ+e1s6isAtMBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQD
            AgEGMB0GA1UdDgQWBBScbSOoTrB9WrIU5pQ0PntbOorALTAKBggqhkjOPQQDAgNJ
            ADBGAiEA8eIPxvk6jsbOkL2v07+axCWzU3xG3DCWG9IbDNpmzw8CIQDsh5pL48pU
            lcEsvdv3ygBitWj2uvNSKeEJzc8tjsijOQ==
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "wallet-connect.eu WE BUILD Access CA (access certificate list)",
        sha256 = "AD:CD:AD:E0:66:1D:52:CA:7B:FB:F8:5C:2F:D8:E5:59:89:78:6D:FF:77:49:36:72:3F:BB:73:C4:7B:6A:B2:58",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIICRjCCAeugAwIBAgIUcXwOWInkCQxGQp+FjYv2PdCpwokwCgYIKoZIzj0EAwIw
            fzELMAkGA1UEBhMCTkwxEDAOBgNVBAgMB1V0cmVjaHQxEDAOBgNVBAcMB1V0cmVj
            aHQxHTAbBgNVBAoMFEthbWVyIHZhbiBLb29waGFuZGVsMS0wKwYDVQQDDCR3YWxs
            ZXQtY29ubmVjdC5ldSBXRSBCVUlMRCBBY2Nlc3MgQ0EwHhcNMjYxMTE2MTIxNzUx
            WhcNMjgxMTE1MTIxNzUxWjB/MQswCQYDVQQGEwJOTDEQMA4GA1UECAwHVXRyZWNo
            dDEQMA4GA1UEBwwHVXRyZWNodDEdMBsGA1UECgwUS2FtZXIgdmFuIEtvb3BoYW5k
            ZWwxLTArBgNVBAMMJHdhbGxldC1jb25uZWN0LmV1IFdFIEJVSUxEIEFjY2VzcyBD
            QTBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABF8f7KsAWprNzNJRCZ4SWrnH2fu3
            b1bmdiAh6S+4iZFrKgWJ5RRfv6q3lXP2DTdaCbo0pg+qLallb9pJw4/BtP6jRTBD
            MBIGA1UdEwEB/wQIMAYBAf8CAQAwDgYDVR0PAQH/BAQDAgEGMB0GA1UdDgQWBBSb
            q/6TH+wCaOhSNKnHqtz/iOPmijAKBggqhkjOPQQDAgNJADBGAiEAvGKx+H4Su7xx
            NhO0czbS7d8B2fOYx5+fhj7YAeu9g3sCIQDz73+WHmb0skq8QOu3vjtq/UslI1Zx
            p3pftOM3lJ8s/A==
            -----END CERTIFICATE-----
        """,
    ),
)
