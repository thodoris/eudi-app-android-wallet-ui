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
 * The CAs on WE BUILD's list of providers of person identification data (PID):
 * `https://tl-api.dev.idunion.info/api/v1/xPnOSuTc/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val PID_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "WE BUILD's CA (PID list)",
        sha256 = "56:8C:B0:A1:93:36:ED:B9:AD:89:C6:DB:BF:27:3F:EA:6B:89:A2:12:12:89:05:81:9B:32:44:64:8F:5A:BE:F1",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDfTCCAySgAwIBAgIQVgCTdE3sftlTyh0Lt+P3AjAKBggqhkjOPQQDAjCByzEL
            MAkGA1UEBhMCTkwxDzANBgNVBAgTBkhlc3NlbjEPMA0GA1UEBxMGTGFuZ2VuMRcw
            FQYDVQQJEw5SaGVpbnN0cmFzc2UgNTEOMAwGA1UEERMFNjMyMjUxQTA/BgNVBAoT
            OFdFQlVJTEQgLSBXUCA0IC0gR3JvdXAgNSAtIFRydXN0IFJlZ2lzdHJ5IEluZnJh
            c3RydWN0dXJlMS4wLAYDVQQDEyVodHRwczovL3dlYnVpbGQtY29uc29ydGl1bS5n
            aXRodWIuaW8vMB4XDTI2MDkxNDE0MDI1MloXDTI5MDMxOTIzNTk1OVowgcsxCzAJ
            BgNVBAYTAk5MMQ8wDQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEXMBUG
            A1UECRMOUmhlaW5zdHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MUEwPwYDVQQKEzhX
            RUJVSUxEIC0gV1AgNCAtIEdyb3VwIDUgLSBUcnVzdCBSZWdpc3RyeSBJbmZyYXN0
            cnVjdHVyZTEuMCwGA1UEAxMlaHR0cHM6Ly93ZWJ1aWxkLWNvbnNvcnRpdW0uZ2l0
            aHViLmlvLzBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABBOLRTYj12pAoL8yi5fQ
            /yc9uW84IeUG5OrhzcaeOMHIcNhl9f7aBPKQ/1VO/KXAbEWK5JsOKUfAaqBo04So
            GU2jgecwgeQwDgYDVR0PAQH/BAQDAgGGMBEGA1UdJQQKMAgGBgQAkTcDADAPBgNV
            HRMBAf8EBTADAQH/MB0GA1UdDgQWBBTcnpxJdKyjlksbTtVcNvXOvIISQzAfBgNV
            HSMEGDAWgBTcnpxJdKyjlksbTtVcNvXOvIISQzBuBgNVHREEZzBlgQ9pbmZvQGlk
            dW5pb24uZXWGUmh0dHBzOi8vYXBpLndhbGxldC5pZHVuaW9uLmluZm8vYXBpL3Yx
            L2lzc3Vlci8wMWEwYTAzOS1mNDg1LTdiMTEtODRkYy1hZjZkZDRlN2ExM2QwCgYI
            KoZIzj0EAwIDRwAwRAIgFMCVLZyaGX6/jPYD6N0uI+CCDPi4ELf9xxf8yIXF6FYC
            IAqslmWb6fXF8HVFA83vpiGIBPou9wCvfiSEf1rUXXU8
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "walt.id test PID IACA (PID list)",
        sha256 = "34:0C:28:AD:E6:F2:01:6E:1F:49:D9:21:2B:52:EE:8F:A0:A8:F6:BE:18:92:31:55:E7:A2:46:07:1A:F9:62:2B",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIB8zCCAZmgAwIBAgIUGM0zTYUq2io+O0t2wCRyLTZ+E9owCgYIKoZIzj0EAwIw
            RDELMAkGA1UEBhMCQVQxFTATBgNVBAoMDHdhbHQuaWQgR21iSDEeMBwGA1UEAwwV
            d2FsdC5pZCB0ZXN0IFBJRCBJQUNBMB4XDTI2MTExNzE1NTQ1OVoXDTI3MTExNzE1
            NTQ1OVowRDELMAkGA1UEBhMCQVQxFTATBgNVBAoMDHdhbHQuaWQgR21iSDEeMBwG
            A1UEAwwVd2FsdC5pZCB0ZXN0IFBJRCBJQUNBMFkwEwYHKoZIzj0CAQYIKoZIzj0D
            AQcDQgAEbdZhS8Y0M06OTqP/1+aFNiVhp4X21GQYlQA2zqguOIIROSRiB2KJPLDf
            u0siuJhak1gthYZ8A5ZEMf6MFr/nDaNpMGcwEgYDVR0TAQH/BAgwBgEB/wIBADAO
            BgNVHQ8BAf8EBAMCAQYwHQYDVR0OBBYEFHZgo/KjxIjuwNq3sDVl37zs96mWMCIG
            A1UdEgQbMBmGF2h0dHBzOi8vd2FsdC5pZC9jb250YWN0MAoGCCqGSM49BAMCA0gA
            MEUCIC9H/Fu67Oae92CPrbbUsCa6qa8mp3x9oyCkKCKAmfGmAiEAvfhz2bdH5MkZ
            qoSjRslBa6j2xyK1CWrpiKsKn1hJYB4=
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "DIGG Wallet Provider Prod PID Issuer CA (PID list)",
        sha256 = "70:4D:F3:7C:34:99:42:D7:F5:6C:80:D4:6E:4F:1C:C4:34:49:52:42:13:E3:F3:4E:D0:58:28:25:00:59:D7:EA",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIB9jCCAZugAwIBAgIIPOcSX1nJtUMwCgYIKoZIzj0EAwIwTjEwMC4GA1UEAwwn
            RElHRyBXYWxsZXQgUHJvdmlkZXIgUHJvZCBQSUQgSXNzdWVyIENBMQ0wCwYDVQQK
            DARESUdHMQswCQYDVQQGEwJTRTAeFw0yNjExMDQxNDAyMzFaFw0zNjExMDExNDAy
            MzFaME4xMDAuBgNVBAMMJ0RJR0cgV2FsbGV0IFByb3ZpZGVyIFByb2QgUElEIElz
            c3VlciBDQTENMAsGA1UECgwERElHRzELMAkGA1UEBhMCU0UwWTATBgcqhkjOPQIB
            BggqhkjOPQMBBwNCAATSingBVUkc/DGfI1F59pGi8BBRJrRIolIcJGbqE2JvSORP
            OcFh3nRHbQ71+OmRU/+yZbBGK6nXx+gpvJXr0Vcho2MwYTAPBgNVHRMBAf8EBTAD
            AQH/MA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQUxeOhhAfg9y0HOmXqjz5mAfHY
            kEcwHwYDVR0jBBgwFoAUxeOhhAfg9y0HOmXqjz5mAfHYkEcwCgYIKoZIzj0EAwID
            SQAwRgIhAK05pM8snlZwaj0iLNmkmfNIlcc2wsexOQ2MKa8sdHTNAiEAsqRw6HJ3
            DVLhZkH9Kj9Je4wr7nydGjya6b2tZ9mS+Ak=
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "Credenco WE BUILD Test IACA (PID list)",
        sha256 = "10:BA:E5:6F:4F:41:26:AE:A0:91:74:C8:40:01:EA:2C:1F:B0:6C:10:8B:9C:3F:44:94:AF:EC:B6:DF:C5:4F:FD",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIICAzCCAaigAwIBAgIUaQVgJvxYIqb6sIqGilmQZM/Avy0wCgYIKoZIzj0EAwIw
            SzELMAkGA1UEBhMCTkwxFjAUBgNVBAoMDUNyZWRlbmNvIEIuVi4xJDAiBgNVBAMM
            G0NyZWRlbmNvIFdFIEJVSUxEIFRlc3QgSUFDQTAeFw0yNjEyMTQxNTM1MzBaFw0y
            OTEyMTMxNTM1MzBaMEsxCzAJBgNVBAYTAk5MMRYwFAYDVQQKDA1DcmVkZW5jbyBC
            LlYuMSQwIgYDVQQDDBtDcmVkZW5jbyBXRSBCVUlMRCBUZXN0IElBQ0EwWTATBgcq
            hkjOPQIBBggqhkjOPQMBBwNCAAQbjtiQl2UUlh3w6CgyPFKIzYYYUh6V3hVpljKi
            XeD+fAWSx/N5MYADiKjMtU/Ezgb23s+pAdZ+u0r+RkUP5jS7o2owaDASBgNVHRMB
            Af8ECDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQUkv2mdZu/oCJ0
            cyEkSSmDHyjSRggwIwYDVR0SBBwwGoYYaHR0cHM6Ly93d3cuY3JlZGVuY28uY29t
            MAoGCCqGSM49BAMCA0kAMEYCIQDtLilFY+YOBLdRsQWYKRVPimcfE23rQb/3daxT
            +v32ggIhAMM/leBfqWbMMFzp3hyy+tss8BQ03emVNUPOuS4Nxsxi
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "NordXDataspace (PID list)",
        sha256 = "D0:91:FF:22:9F:56:05:F1:47:E1:50:DA:00:04:29:A2:3F:59:AC:8C:48:F0:C8:B6:51:B4:40:63:A9:75:86:69",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIB2zCCAYCgAwIBAgIUSVc/gC9YMGwz5N0hTk/rZSESamgwCgYIKoZIzj0EAwIw
            UzELMAkGA1UEBhMCU0UxEjAQBgNVBAgMCVN0b2NraG9sbTEXMBUGA1UECgwOTm9y
            ZFhEYXRhc3BhY2UxFzAVBgNVBAMMDk5vcmRYRGF0YXNwYWNlMB4XDTI2MTAwNjEw
            MzMyOFoXDTM2MTAwMzEwMzMyOFowUzELMAkGA1UEBhMCU0UxEjAQBgNVBAgMCVN0
            b2NraG9sbTEXMBUGA1UECgwOTm9yZFhEYXRhc3BhY2UxFzAVBgNVBAMMDk5vcmRY
            RGF0YXNwYWNlMFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEJQphN+vTWeygUQoM
            O5gPxUCeIDREt0scspGzUhszUKrmFFmGcOn2swBPnqJKyeZeVE53A2mj4ULN6RXw
            4ZyymKMyMDAwDwYDVR0TAQH/BAUwAwEB/zAdBgNVHQ4EFgQUZLRLT6G7jPMEGFbg
            sUMCevRqXIIwCgYIKoZIzj0EAwIDSQAwRgIhANaiagoF2iqkkp/p9jszwfBKeSjX
            WXqlSogMtp4ubLJ2AiEA0c0T33l03dVoh6KVm/3la64jUbHdbXRlqa+4i2gk6yk=
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "WE BUILD Consortium (PID list)",
        sha256 = "74:95:05:EA:4A:81:8B:DE:8B:A5:D2:05:1E:53:97:EC:7D:28:4D:64:07:92:1A:27:AE:9F:C7:51:17:06:1F:E8",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIB7jCCAZSgAwIBAgIUcBo6OETW+/sUlZNOojbmPx/POrowCgYIKoZIzj0EAwIw
            XTELMAkGA1UEBhMCU0UxEjAQBgNVBAgMCVN0b2NraG9sbTEcMBoGA1UECgwTV0Ug
            QlVJTEQgQ29uc29ydGl1bTEcMBoGA1UEAwwTV0UgQlVJTEQgQ29uc29ydGl1bTAe
            Fw0yNjEyMTAxNDMxMDZaFw0zNjEyMDcxNDMxMDZaMF0xCzAJBgNVBAYTAlNFMRIw
            EAYDVQQIDAlTdG9ja2hvbG0xHDAaBgNVBAoME1dFIEJVSUxEIENvbnNvcnRpdW0x
            HDAaBgNVBAMME1dFIEJVSUxEIENvbnNvcnRpdW0wWTATBgcqhkjOPQIBBggqhkjO
            PQMBBwNCAASYwdtVtJlI5yjis8iH26XMBb2DDr8LPLirRxxFSv7SVPfWpqZ8WdtM
            fXEl0pvG0cmpBk46v/U9R1bbMySqHiLDozIwMDAPBgNVHRMBAf8EBTADAQH/MB0G
            A1UdDgQWBBR2kmSQ/ikVykepd7gT12H/JoC6FjAKBggqhkjOPQQDAgNIADBFAiEA
            gGeK/fOEJjoue73pItJIWHUtJXA2XZucmpnUZpKhpQkCIAEZ/i4E2FnKbfOCm8d7
            7LUUqtNgoFSE5f0uYfCVEzow
            -----END CERTIFICATE-----
        """,
    ),
)
