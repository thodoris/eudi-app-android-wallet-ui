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
 * The CAs on WE BUILD's list of issuers of qualified attestations (QEAA):
 * `https://tl-api.dev.idunion.info/api/v1/4wdwrdSO/etsi/tl.xml`. The first is the one that signed the
 * list. How to renew them: grnetlab/pilots/webuild/README.md.
 */
internal val QEAA_CAS: List<CaCertificate> = listOf(
    CaCertificate(
        label = "WE BUILD's CA (QEAA list)",
        sha256 = "95:B3:F9:DB:C0:71:EF:AC:B8:00:15:84:3B:AF:C2:5B:B9:7E:D5:61:9F:BE:67:21:67:14:F7:9F:A8:CC:5E:09",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIDfzCCAySgAwIBAgIQf2sr79rHnySanU/T1oK3QTAKBggqhkjOPQQDAjCByzEL
            MAkGA1UEBhMCTkwxDzANBgNVBAgTBkhlc3NlbjEPMA0GA1UEBxMGTGFuZ2VuMRcw
            FQYDVQQJEw5SaGVpbnN0cmFzc2UgNTEOMAwGA1UEERMFNjMyMjUxQTA/BgNVBAoT
            OFdFQlVJTEQgLSBXUCA0IC0gR3JvdXAgNSAtIFRydXN0IFJlZ2lzdHJ5IEluZnJh
            c3RydWN0dXJlMS4wLAYDVQQDEyVodHRwczovL3dlYnVpbGQtY29uc29ydGl1bS5n
            aXRodWIuaW8vMB4XDTI2MDkxNDE0MDQyNVoXDTI5MDMxOTIzNTk1OVowgcsxCzAJ
            BgNVBAYTAk5MMQ8wDQYDVQQIEwZIZXNzZW4xDzANBgNVBAcTBkxhbmdlbjEXMBUG
            A1UECRMOUmhlaW5zdHJhc3NlIDUxDjAMBgNVBBETBTYzMjI1MUEwPwYDVQQKEzhX
            RUJVSUxEIC0gV1AgNCAtIEdyb3VwIDUgLSBUcnVzdCBSZWdpc3RyeSBJbmZyYXN0
            cnVjdHVyZTEuMCwGA1UEAxMlaHR0cHM6Ly93ZWJ1aWxkLWNvbnNvcnRpdW0uZ2l0
            aHViLmlvLzBZMBMGByqGSM49AgEGCCqGSM49AwEHA0IABOfaFau75EaVUmsFMLe9
            ljCR9KvLwSNZXD6ifzBZ1N4XasXh4Kqve97a60KE5Xh2zLo62W9LSZ3ODcrCE4j1
            MbSjgecwgeQwDgYDVR0PAQH/BAQDAgGGMBEGA1UdJQQKMAgGBgQAkTcDADAPBgNV
            HRMBAf8EBTADAQH/MB0GA1UdDgQWBBR7PYFhoNgtEaiRWYC5fbEh/Mv29DAfBgNV
            HSMEGDAWgBR7PYFhoNgtEaiRWYC5fbEh/Mv29DBuBgNVHREEZzBlgQ9pbmZvQGlk
            dW5pb24uZXWGUmh0dHBzOi8vYXBpLndhbGxldC5pZHVuaW9uLmluZm8vYXBpL3Yx
            L2lzc3Vlci8wMWEwYTAzYi02MjIyLTdiNDItYjMwNy1mZWRjOWU3NWZhMTcwCgYI
            KoZIzj0EAwIDSQAwRgIhAJUfrhEtg5WbElBh7Y3FOQ+cKmO3/5fyXbwJ8jmrpXru
            AiEAzoTSiSpFF/5Suaxzb9owvlThBENcjqmg2pPbZ/cEWKw=
            -----END CERTIFICATE-----
        """,
    ),
    CaCertificate(
        label = "TEST Digidentity Business Qualified CA (QEAA list)",
        sha256 = "03:0D:EA:E9:2D:44:57:0A:DE:A2:81:03:94:8A:68:1D:BB:84:66:E3:CB:68:60:E2:D8:4E:63:4D:E8:3A:BB:C9",
        pem = """
            -----BEGIN CERTIFICATE-----
            MIIHMDCCBRigAwIBAgIQIwrhOmX3kuaS6hK+sS2VOTANBgkqhkiG9w0BAQsFADBQ
            MSYwJAYDVQQDDB1URVNUIERpZ2lkZW50aXR5IFNTQ0QgUm9vdCBDQTEZMBcGA1UE
            CgwQRGlnaWRlbnRpdHkgQi5WLjELMAkGA1UEBhMCTkwwHhcNMTkwMzEyMTYxMDAy
            WhcNNDQwMzA1MTYwNzQ5WjByMS8wLQYDVQQDEyZURVNUIERpZ2lkZW50aXR5IEJ1
            c2luZXNzIFF1YWxpZmllZCBDQTEXMBUGA1UEYRMOTlRSTkwtMjczMjI2MzExGTAX
            BgNVBAoTEERpZ2lkZW50aXR5IEIuVi4xCzAJBgNVBAYTAk5MMIICIjANBgkqhkiG
            9w0BAQEFAAOCAg8AMIICCgKCAgEAysE5JrK1rcrnIKApONdqIDMD4V700nvxSoMV
            Vvl/HeNz7lU2V97MjznifR3pyxuTMH499C9f7iioMVMrLZGhImsmkSZmJneYjpYU
            63gDpud42rZAlXHT/8HEIgh4LL8xcF90IzrWLBlymhKqyXw24wqz3I9ID1aa4Ke6
            56+Y1AfT8fwdD0T8OMOMlFt1wTQCC5Aun9V5qvp+7SwWkPWghZ8hBwAAQVEEg8Gw
            LZNMNx631axBa1D+e89qH7VJk8JB8YWFtQsriHOJUp9usRiYGNKCIwsoNYSPdD7G
            lgwyJN4q8a1xdxzW8kz5Xch2JZsFys/tajsE8mW/hiYhdw/49EXjidzQLu6nszNS
            bP2tUweLo9Y0a5PRLYfJy4eQ0YEBKwssSZe/nLsIwuGk1ZozemvWs61JST4w/B/i
            +3AvXahm4HzHTnDfa5S+t68lnbvfA0Z61g+lNtPd3fnC14G3QyCNrU9sT/y/73iS
            GZIwphjMjoMaMrfE4RXq2NyqKsSjxflv6FWdJJQhKMjPqiIHOH6bihD6F+Spz7ap
            V4f+BnwIN4DicE5bQd8EkK5Gz2zipU/cWC+cQAF3b0H69N5fjLJ6lL8dw3ZgfdxT
            NzQOLOHbcvqFzE+9GMrVh5Ouu4Z85C245Xk28DffO4bI5yFQEj9Ga//29vWEuWuF
            ah1xWy8CAwEAAaOCAeIwggHeMBIGA1UdEwEB/wQIMAYBAf8CAQAwHwYDVR0jBBgw
            FoAUI8fTF7ZxbCa/hhNHkUXZo9jY12EwcgYIKwYBBQUHAQEEZjBkMGIGCCsGAQUF
            BzAChlZodHRwOi8vY2VydGlmaWNhdGVzLnNzY2QucHJlcHJvZC5kaWdpZGVudGl0
            eS1wa2kuY29tL1RFU1QtRGlnaWRlbnRpdHktU1NDRC1Sb290LUNBLnBlbTBtBgNV
            HSAEZjBkMA0GCysGAQQBgo0nAwIBMA0GCysGAQQBgo0nAwICMEQGCysGAQQBgo0n
            AwIDMDUwMwYIKwYBBQUHAgEWJ2h0dHBzOi8vY3BzLnByZXByb2QuZGlnaWRlbnRp
            dHktcGtpLmNvbTA1BgNVHSUELjAsBggrBgEFBQcDAgYIKwYBBQUHAwQGCisGAQQB
            gjcKAwwGCisGAQQBgjcKAwQwXgYDVR0fBFcwVTBToFGgT4ZNaHR0cDovL2NybC5z
            c2NkLnByZXByb2QuZGlnaWRlbnRpdHktcGtpLmNvbS9URVNULURpZ2lkZW50aXR5
            LVNTQ0QtUm9vdC1DQS5kZXIwHQYDVR0OBBYEFDmOU2G7fFI6G0sEgS0jbynVxwAE
            MA4GA1UdDwEB/wQEAwIBBjANBgkqhkiG9w0BAQsFAAOCAgEATPMxnrxNlsGAt712
            kGCSwlHuOv4iEMYJ7KB00RbYjj44lXYm8ajP63GiF5getCLiVJqurT8IaRT3UeNf
            QcN/xf4Miv/WpmnqwrIskDh5tO07T390kkvcKBeTay/tya0RtKHanNG7wExxKc1h
            yMmdl47elUfKOkUXrBOPbKINgjBwQelUaQSTL2kd1sIYv8q7RhIRcbSPMin2teSZ
            Ef9GwU3w/UyI9LH47lUUZZRrDEfGInMoq4Bn8gPHCNl5Zu+h3Vx8tLZ16L9TKrtB
            wFkjLF9w8FZhnTDFrGuXo56qqIcfkQI+p8TOq3bgrePmIMmBDGBUsInp1qv/Lbfz
            RtzqbEEcVnf14yZ2S0EY3/XtdBr1xil0U07goPu5HLqjCt0s/eFVM27p2YqeWSTu
            RkFsD63RE6wjsB5ZCAqDd0qabI5qqpZoHolh7g5RUliTHRh7gegEuWMk2BW1OIS4
            SKRNHBpXsekQ78+VRtjYOVQdt39evEEv3Sma4YuNxZrV3l/thGsP8DCK0akAnu35
            VhptE/0s60IWQn76Hn5GezW3LE6MwvtkfoyrXmdBRf6+UPvx1/0oGKZdm1nqvvc3
            l1TAkicyIGe1yyvC9L7+oB6I7yXA/YbRJbqk6L7FWrU78KkNfcH6ETSHwid3yb3b
            xzU5JKhwGP+ZzlxqqbCEYHawY4w=
            -----END CERTIFICATE-----
        """,
    ),
)
