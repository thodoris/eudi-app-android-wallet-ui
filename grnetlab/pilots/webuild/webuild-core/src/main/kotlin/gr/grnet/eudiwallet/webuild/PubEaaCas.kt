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
 * The CAs on WE BUILD's list of issuers of public bodies' attestations (PuB-EAA):
 * `https://tl-api.dev.idunion.info/api/v1/OsVKoh6j/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val PUB_EAA_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "WE BUILD's CA (PuB-EAA list)",
        sha256 = "F6:BA:45:3D:F0:13:EB:4F:2A:DD:58:F5:6B:2B:60:D3:0A:86:21:45:48:11:97:8E:10:A2:74:38:A9:AF:55:7E",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDfjCCAyWgAwIBAgIRAIQ4dUuVCG/wO5cEIOlOd3gwCgYIKoZIzj0EAwIwgcsx
            CzAJBgNVBAYTAk5MMQ8wDQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEX
            MBUGA1UECRMOUmhlaW5zdHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MUEwPwYDVQQK
            EzhXRUJVSUxEIC0gV1AgNCAtIEdyb3VwIDUgLSBUcnVzdCBSZWdpc3RyeSBJbmZy
            YXN0cnVjdHVyZTEuMCwGA1UEAxMlaHR0cHM6Ly93ZWJ1aWxkLWNvbnNvcnRpdW0u
            Z2l0aHViLmlvLzAeFw0yNjA5MTQxNDA4NTZaFw0yOTAzMTkyMzU5NTlaMIHLMQsw
            CQYDVQQGEwJOTDEPMA0GA1UECBMGSGVzc2VuMQ8wDQYDVQQHEwZMYW5nZW4xFzAV
            BgNVBAkTDlJoZWluc3RyYXNzZSA1MQ4wDAYDVQQREwU2MzIyNTFBMD8GA1UEChM4
            V0VCVUlMRCAtIFdQIDQgLSBHcm91cCA1IC0gVHJ1c3QgUmVnaXN0cnkgSW5mcmFz
            dHJ1Y3R1cmUxLjAsBgNVBAMTJWh0dHBzOi8vd2VidWlsZC1jb25zb3J0aXVtLmdp
            dGh1Yi5pby8wWTATBgcqhkjOPQIBBggqhkjOPQMBBwNCAAQIb5pXB94ZwUR9s3gd
            kDSJkLarrbe56MbE2aAEewnxDFltLgeOa3VZ/Xfjp/VN0BFieZr4uAQ1sGy3ofK7
            5fV+o4HnMIHkMA4GA1UdDwEB/wQEAwIBhjARBgNVHSUECjAIBgYEAJE3AwAwDwYD
            VR0TAQH/BAUwAwEB/zAdBgNVHQ4EFgQUmDlDkavCSPT3OmyavvoikDMn1kAwHwYD
            VR0jBBgwFoAUmDlDkavCSPT3OmyavvoikDMn1kAwbgYDVR0RBGcwZYEPaW5mb0Bp
            ZHVuaW9uLmV1hlJodHRwczovL2FwaS53YWxsZXQuaWR1bmlvbi5pbmZvL2FwaS92
            MS9pc3N1ZXIvMDFhMGEwM2YtODM3NC03ZjIxLWJmOWQtMGJiZDU2ZjJiMDVjMAoG
            CCqGSM49BAMCA0cAMEQCIAMCG1j0Bkl97ycIdZeMEWOFex4WDslr4VB3me2z/guW
            AiAtNFy6httj9UGgFaEbpBAlRvbi+UBVhqYCKQ5/BVfbLw==
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "iGrant Technologies AB Access CA (PuB-EAA list)",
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
        label = "Bolagsverket (PuB-EAA list)",
        sha256 = "0B:10:06:25:83:0A:79:BA:F2:E5:FC:B2:DA:EA:86:4E:D6:D3:C4:04:0E:76:0F:5D:6A:B6:19:EB:46:60:84:C0",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIB4jCCAYigAwIBAgIUfqsJKtgu4lQeox9aXNKhTBoNys4wCgYIKoZIzj0EAwIw
            VzELMAkGA1UEBhMCU0UxGDAWBgNVBAgMD1bDpHN0ZXJub3JybGFuZDEVMBMGA1UE
            CgwMQm9sYWdzdmVya2V0MRcwFQYDVQQDDA5ib2xhZ3N2ZXJrZXQtMjAeFw0yNjA5
            MjMxMTUyMDlaFw0zNjA5MjAxMTUyMDlaMFcxCzAJBgNVBAYTAlNFMRgwFgYDVQQI
            DA9Ww6RzdGVybm9ycmxhbmQxFTATBgNVBAoMDEJvbGFnc3ZlcmtldDEXMBUGA1UE
            AwwOYm9sYWdzdmVya2V0LTIwWTATBgcqhkjOPQIBBggqhkjOPQMBBwNCAATRVFlV
            y533VxH0hRaUYHa9WCZ5/ZyahjbRC2z/WXicLk309U2LPwvp6d5ymfXNGPOk9aZn
            rsLs0FtucCpy0atSozIwMDAPBgNVHRMBAf8EBTADAQH/MB0GA1UdDgQWBBTWCGAW
            1mW4+0/CFQ0e1T/EwRdozjAKBggqhkjOPQQDAgNIADBFAiEAh5V9VtK8qsnADfRa
            JuOmL4H+KkVTPYe6k5ZQRFvUecwCIDNhKd4GNObdWI8m/ibB1uP3CBYJ7wFnEIpS
            TaDKcJF/
            -----END CERTIFICATE-----
        """,
    ),
)
