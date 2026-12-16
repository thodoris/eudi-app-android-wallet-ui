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
 * The CAs on WE BUILD's list of issuers of non-qualified attestations (EAA):
 * `https://tl-api.dev.idunion.info/api/v1/TwJYLuh0/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val NON_QUALIFIED_EAA_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "IDunion's CA (EAA list)",
        sha256 = "0B:F7:24:A6:3D:BF:77:23:DB:CD:66:8B:B7:89:DD:0E:F3:1A:6B:AC:09:A0:93:91:BD:CB:20:90:A8:7A:77:E3",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDBTCCAqygAwIBAgIQXNhGXiWDDb5VT/1T8qoPCzAKBggqhkjOPQQDAjCBjzEL
            MAkGA1UEBhMCREUxDzANBgNVBAgTBkhlc3NlbjEPMA0GA1UEBxMGTGFuZ2VuMRcw
            FQYDVQQJEw5SaGVpbnN0cmFzc2UgNTEOMAwGA1UEERMFNjMyMjUxFDASBgNVBAoT
            C0lEdW5pb24gU0NFMR8wHQYDVQQDExZodHRwczovL3d3dy5pZHVuaW9uLmV1MB4X
            DTI2MDkxNDE0MTExOFoXDTI5MDMxOTIzNTk1OVowgY8xCzAJBgNVBAYTAkRFMQ8w
            DQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEXMBUGA1UECRMOUmhlaW5z
            dHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MRQwEgYDVQQKEwtJRHVuaW9uIFNDRTEf
            MB0GA1UEAxMWaHR0cHM6Ly93d3cuaWR1bmlvbi5ldTBZMBMGByqGSM49AgEGCCqG
            SM49AwEHA0IABD3W+51YUMeoLo88SalHGnNj2o94Rj/vM/Sk8umWK1T2T0IVgCSZ
            dvKYNE8tHiYExr0ylf8HfcSsIM2WeYHwt42jgecwgeQwDgYDVR0PAQH/BAQDAgGG
            MBEGA1UdJQQKMAgGBgQAkTcDADAPBgNVHRMBAf8EBTADAQH/MB0GA1UdDgQWBBSx
            VP1xh2THpojoBO9LmMaYtSZ2njAfBgNVHSMEGDAWgBSxVP1xh2THpojoBO9LmMaY
            tSZ2njBuBgNVHREEZzBlgQ9pbmZvQGlkdW5pb24uZXWGUmh0dHBzOi8vYXBpLndh
            bGxldC5pZHVuaW9uLmluZm8vYXBpL3YxL2lzc3Vlci8wMWEwYTA0MS05ZGIwLTdm
            MzgtOGE5Zi05ZmUxNzE4ODE0ZTAwCgYIKoZIzj0EAwIDRwAwRAIgem5RdsfHvA4g
            TPBoP3XzOuFy2Ee08ZdKV0tcqcsUHf8CIHdjt0nIlAB/RXLjK14u0vFjvkRGdjBe
            xFJJgY1lZvUN
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "Piggy Bank (EAA list)",
        sha256 = "D9:FE:D5:F5:FC:99:C1:77:42:8E:9F:9E:A8:21:3E:4D:26:AB:A1:20:22:EF:78:A4:E4:E0:76:21:BF:F9:13:31",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIByjCCAXCgAwIBAgIUO4I870PaulS5BTYMAoqlom2ErowwCgYIKoZIzj0EAwIw
            SzELMAkGA1UEBhMCU0UxEjAQBgNVBAgMCVN0b2NraG9sbTETMBEGA1UECgwKUGln
            Z3kgQmFuazETMBEGA1UEAwwKUGlnZ3kgQmFuazAeFw0yNjEwMDYwODQ5NDZaFw0z
            NjEwMDMwODQ5NDZaMEsxCzAJBgNVBAYTAlNFMRIwEAYDVQQIDAlTdG9ja2hvbG0x
            EzARBgNVBAoMClBpZ2d5IEJhbmsxEzARBgNVBAMMClBpZ2d5IEJhbmswWTATBgcq
            hkjOPQIBBggqhkjOPQMBBwNCAATrT1BW7AZhnfRpeT83FElbbuAevOhHMqUGH4dv
            bB5k1sFr6uFsxm9daABHEr3EagHaVslR5x3XDtlB4yAr15H0ozIwMDAPBgNVHRMB
            Af8EBTADAQH/MB0GA1UdDgQWBBSyrcijj4/mtSS+eLArdyfZNoH2iDAKBggqhkjO
            PQQDAgNIADBFAiAeSmDtLT9YBxQPV4DKGXEGQ6soqWAmMJ8kY/3884EZzgIhAPVo
            Yqyv3fOPBUZzkES7seUrrBhgS8/9rneRCxvZvY8s
            -----END CERTIFICATE-----
        """,
    ),
)
