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

package gr.grnet.eudiwallet.demos

import gr.grnet.eudiwallet.profile.BuiltInProfiles

/**
 * The demos on the EU's test servers, for people who know little about wallets. A name in quotes is a
 * button or a label: of the EU's pages, which are in English only (read in `eudi-web-verifier` v0.13.1
 * and in the issuer's form, 2026-12-24), or of this wallet in the text's own language (BuildDemosTest
 * in the app checks those against the screens).
 */
object EuTestDemos {
    /** The EU's test verifier. If it moves, this is the one line to change. */
    const val VERIFIER = "https://verifier.eudiw.dev"

    /** Of the profile's issuers, the one whose form takes any invented person. */
    private const val ISSUER = "https://issuer.eudiw.dev"

    private const val ADD_FROM_ISSUER =
        "In the list, choose the one under $ISSUER. On its pages choose “FormEU” (if “Country Selection” comes " +
            "first, choose that), with “Submit” after each, and fill in the form with invented data."
    private const val ADD_FROM_ISSUER_GREEK =
        "Στη λίστα επιλέξτε αυτήν κάτω από το $ISSUER. Στις σελίδες του επιλέξτε «FormEU» (αν προηγείται το " +
            "«Country Selection», επιλέξτε πρώτα αυτό), πατώντας «Submit» μετά από κάθε επιλογή, και " +
            "συμπληρώστε τη φόρμα με φανταστικά στοιχεία."

    private const val PID_PAGE_NAME = "Person Identification Data (PID)"
    private const val LICENCE_PAGE_NAME = "Mobile Driving Licence (MDL)"

    /** The issuer's form asks for all these details of every ID. */
    private val pid = DemoDocument(
        type = "eu.europa.ec.eudi.pid.1",
        details = setOf("family_name", "given_name", "birth_date", "nationality"),
        name = LocalText("Digital ID (PID)", "Ψηφιακή ταυτότητα (PID)"),
        howToAdd = LocalText(
            "$ADD_FROM_ISSUER It can take a minute or two: add it before the audience is there.",
            "$ADD_FROM_ISSUER_GREEK Μπορεί να πάρει ένα-δύο λεπτά: προσθέστε την πριν έρθει το κοινό.",
        ),
    )

    /** In the issuer's form “over 18” is optional, and is not worked out from the date of birth. */
    private val licence = DemoDocument(
        type = "org.iso.18013.5.1.mDL",
        details = setOf("age_over_18"),
        name = LocalText("Driving licence with the “over 18” detail", "Άδεια οδήγησης με το στοιχείο «άνω των 18»"),
        howToAdd = LocalText(
            "$ADD_FROM_ISSUER In the form, press “Add Optional Attributes”, add “Age Over 18” and switch it on: " +
                "without it the licence does not serve this demo.",
            "$ADD_FROM_ISSUER_GREEK Στη φόρμα πατήστε «Add Optional Attributes», προσθέστε το «Age Over 18» και " +
                "ενεργοποιήστε το: χωρίς αυτό η άδεια δεν κάνει για αυτή την επίδειξη.",
        ),
    )

    val PROVE_WHO_YOU_ARE = Demo(
        id = "prove-who-you-are",
        title = LocalText("Prove who you are", "Αποδείξτε ποιοι είστε"),
        shows = LocalText(
            "A website asks for two details of the digital ID, and gets only those two.",
            "Ένας ιστότοπος ζητά δύο στοιχεία της ψηφιακής ταυτότητας και παίρνει μόνο αυτά τα δύο.",
        ),
        profile = BuiltInProfiles.UPSTREAM_DEMO.id,
        documents = listOf(pid),
        steps = listOf(
            ask(PID_PAGE_NAME, "Family name", "Birthdate"),
            openInWallet(
                notice = LocalText(
                    "The wallet says who asks and lists what they want, before anything is sent.",
                    "Το πορτοφόλι δείχνει ποιος ζητά και τι ακριβώς, πριν σταλεί οτιδήποτε.",
                ),
            ),
            share(
                notice = LocalText(
                    "The website got the two details. The rest of the ID, such as the given name and the " +
                        "nationality, stayed in the wallet. With a photocopy it would have everything.",
                    "Ο ιστότοπος πήρε τα δύο στοιχεία. Τα υπόλοιπα της ταυτότητας, όπως το όνομα και η " +
                        "ιθαγένεια, έμειναν στο πορτοφόλι. Με μια φωτοτυπία θα τα είχε όλα.",
                ),
            ),
            explain(
                notice = LocalText(
                    "In plain words: who asked and what was sent. It also says that the website can recognise " +
                        "you again: a family name with a date of birth is enough.",
                    "Με απλά λόγια: ποιος ζήτησε και τι στάλθηκε. Λέει και ότι ο ιστότοπος μπορεί να σας " +
                        "αναγνωρίσει ξανά: αρκεί το επώνυμο με την ημερομηνία γέννησης.",
                ),
            ),
        ),
    )

    val PROVE_YOUR_AGE = Demo(
        id = "prove-your-age",
        title = LocalText("Prove your age", "Αποδείξτε την ηλικία σας"),
        shows = LocalText(
            "A website learns that you are over 18, but not your name or your date of birth.",
            "Ένας ιστότοπος μαθαίνει ότι είστε άνω των 18, όχι όμως το όνομα ή την ημερομηνία γέννησής σας.",
        ),
        profile = BuiltInProfiles.UPSTREAM_DEMO.id,
        documents = listOf(licence),
        steps = listOf(
            ask(LICENCE_PAGE_NAME, "Age over 18"),
            openInWallet(
                notice = LocalText(
                    "The website asks one question with a yes or no answer. It does not ask for the date of birth.",
                    "Ο ιστότοπος κάνει μία ερώτηση με απάντηση ναι ή όχι. Δεν ζητά την ημερομηνία γέννησης.",
                ),
            ),
            share(
                notice = LocalText(
                    "The website got the answer with the issuer's signature, so it need not take your word for " +
                        "it. It also sees that the answer comes from a driving licence, but not whose.",
                    "Ο ιστότοπος πήρε την απάντηση με την υπογραφή του εκδότη, άρα δεν βασίζεται στον λόγο σας. " +
                        "Βλέπει και ότι προέρχεται από άδεια οδήγησης, όχι όμως ποιανού.",
                ),
            ),
            explain(
                notice = LocalText(
                    "One detail was sent. To whether the website could recognise you again, it answers " +
                        "“Possibly”: a document can carry the same technical marks each time you show it.",
                    "Στάλθηκε ένα μόνο στοιχείο. Στο αν ο ιστότοπος μπορεί να σας αναγνωρίσει ξανά, απαντά " +
                        "«Ίσως»: ένα έγγραφο μπορεί να φέρει τα ίδια τεχνικά χαρακτηριστικά κάθε φορά που το δείχνετε.",
                ),
            ),
        ),
    )

    val SAY_NO = Demo(
        id = "say-no",
        title = LocalText("Say no", "Πείτε όχι"),
        shows = LocalText(
            "A website asks, you refuse, and it gets none of your data.",
            "Ένας ιστότοπος ζητά, εσείς αρνείστε, και δεν παίρνει κανένα στοιχείο σας.",
        ),
        profile = BuiltInProfiles.UPSTREAM_DEMO.id,
        documents = listOf(pid),
        steps = listOf(
            ask(PID_PAGE_NAME, "Family name", "Birthdate", "Nationality"),
            openInWallet(
                notice = LocalText(
                    "Up to here the website has asked, but has received no data.",
                    "Ως εδώ ο ιστότοπος έχει ζητήσει, αλλά δεν έχει λάβει κανένα στοιχείο.",
                ),
            ),
            DemoStep(
                text = LocalText("Press “Cancel”.", "Πατήστε «Ακύρωση»."),
                notice = LocalText(
                    "The wallet does not tell the website that you refused. On a computer its page waits for two " +
                        "minutes and then says that no answer came.",
                    "Το πορτοφόλι δεν λέει στον ιστότοπο ότι αρνηθήκατε. Σε υπολογιστή, η σελίδα του περιμένει " +
                        "δύο λεπτά και μετά λέει ότι δεν ήρθε απάντηση.",
                ),
            ),
            explain(
                notice = LocalText(
                    "The request is in the history, with nothing sent.",
                    "Το αίτημα είναι στο ιστορικό, χωρίς να έχει σταλεί τίποτα.",
                ),
            ),
        ),
    )

    val WHAT_THEY_KNOW_ABOUT_ME = Demo(
        id = "what-they-know-about-me",
        title = LocalText("What they know about me", "Τι γνωρίζουν για μένα"),
        shows = LocalText(
            "Two small requests from the same website add up, and the wallet keeps count.",
            "Δύο μικρά αιτήματα του ίδιου ιστότοπου αθροίζονται, και το πορτοφόλι τα θυμάται.",
        ),
        profile = BuiltInProfiles.UPSTREAM_DEMO.id,
        documents = listOf(pid),
        steps = listOf(
            ask(PID_PAGE_NAME, "Nationality"),
            openInWallet(),
            share(
                notice = LocalText(
                    "One detail, and it seems harmless.",
                    "Ένα στοιχείο, και μοιάζει ακίνδυνο.",
                ),
            ),
            ask(PID_PAGE_NAME, "Given name"),
            openInWallet(),
            share(
                notice = LocalText(
                    "Again one detail. The website now has both.",
                    "Πάλι ένα στοιχείο. Τώρα ο ιστότοπος έχει και τα δύο.",
                ),
            ),
            DemoStep(
                text = LocalText(
                    "Come back here, open the list and choose the one at the top: whoever received data last.",
                    "Επιστρέψτε εδώ, ανοίξτε τη λίστα και επιλέξτε την υπηρεσία που είναι στην κορυφή: " +
                        "αυτήν που έλαβε στοιχεία τελευταία.",
                ),
                notice = LocalText(
                    "The list adds up all that this website received, in your other demos too. It comes from the " +
                        "wallet's history, which is on this phone only.",
                    "Η λίστα αθροίζει όλα όσα έλαβε αυτός ο ιστότοπος, και στις άλλες επιδείξεις σας. Προέρχεται " +
                        "από το ιστορικό του πορτοφολιού, που υπάρχει μόνο σε αυτό το τηλέφωνο.",
                ),
                action = DemoAction.OpenScreen(WalletScreen.WHAT_THEY_KNOW),
            ),
        ),
    )

    val ALL = listOf(PROVE_WHO_YOU_ARE, PROVE_YOUR_AGE, SAY_NO, WHAT_THEY_KNOW_ABOUT_ME)

    /** [document] and [attributes]: as the page names them. */
    private fun ask(document: String, vararg attributes: String) = DemoStep(
        text = LocalText(
            "Open $VERIFIER on a computer. The button opens it here, but on a phone the page may not show all " +
                "its buttons. Choose “$document”, “Specific attributes” " +
                "and “mso_mdoc”, then “Next”. Press “Select Attributes”, tick only " +
                "${attributes.joinToString { "“$it”" }}, and press “Select”, “Next” and “Submit”.",
            "Ανοίξτε το $VERIFIER σε υπολογιστή. Το κουμπί το ανοίγει εδώ, αλλά σε τηλέφωνο η σελίδα ίσως δεν " +
                "δείχνει όλα τα κουμπιά της. Επιλέξτε «$document», «Specific attributes» " +
                "και «mso_mdoc», μετά «Next». Πατήστε «Select Attributes», επιλέξτε μόνο " +
                "${attributes.joinToString { "«$it»" }}, και πατήστε «Select», «Next» και «Submit».",
        ),
        action = DemoAction.OpenPage(VERIFIER),
    )

    private fun openInWallet(notice: LocalText? = null) = DemoStep(
        text = LocalText(
            "On a computer: scan its QR code from the wallet's home screen, “Authenticate”, “Online”. The page " +
                "waits for two minutes; if it gives up, reload it. On this phone: press “OPEN WITH YOUR WALLET”, " +
                "and choose this wallet if Android asks. Then tap the document to see what is asked.",
            "Σε υπολογιστή: σαρώστε τον κωδικό QR από την αρχική οθόνη του πορτοφολιού, «Ταυτοποίηση», " +
                "«Διαδικτυακά». Η σελίδα περιμένει δύο λεπτά· αν σταματήσει, φορτώστε την ξανά. Σε αυτό το " +
                "τηλέφωνο: πατήστε «OPEN WITH YOUR WALLET» και επιλέξτε αυτό το πορτοφόλι, αν ρωτήσει το " +
                "Android. Μετά πατήστε στο έγγραφο για να δείτε τι ζητείται.",
        ),
        notice = notice,
    )

    private fun share(notice: LocalText) = DemoStep(
        text = LocalText(
            "Press “Share” and confirm, then “Close”. If you asked from this phone, that opens the result page. " +
                "On the page, here or on the computer, “View Content” shows what arrived.",
            "Πατήστε «Κοινοποίηση» και επιβεβαιώστε, μετά «Κλείσιμο». Αν ζητήσατε από αυτό το τηλέφωνο, ανοίγει " +
                "η σελίδα με το αποτέλεσμα. Στη σελίδα, εδώ ή στον υπολογιστή, το «View Content» δείχνει " +
                "τι έφτασε.",
        ),
        notice = notice,
    )

    private fun explain(notice: LocalText) = DemoStep(
        text = LocalText(
            "Come back here and open the explanation.",
            "Επιστρέψτε εδώ και ανοίξτε την εξήγηση.",
        ),
        notice = notice,
        action = DemoAction.OpenScreen(WalletScreen.LATEST_EXPLANATION),
    )
}
