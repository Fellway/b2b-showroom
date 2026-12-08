package pl.wizytowka.identity.domain;

import pl.wizytowka.shared.domain.CatalogLanguage;

import java.util.EnumMap;
import java.util.Map;

/**
 * Wzorcowe treści e-maili transakcyjnych (D23, D34) we wszystkich językach, w których dany e-mail wychodzi.
 * Używane, dopóki marka nie zapisze własnej treści w panelu, i po „przywróć domyślny”. Zawierają wyłącznie
 * zmienne aplikacji ({@code {brand}}, {@code {validity}}) — nigdy dane wpisane przez kupca.
 */
public final class EmailTemplateDefaults {

    private static final Map<EmailTemplateKind, Map<CatalogLanguage, EmailContent>> DEFAULTS =
            new EnumMap<>(EmailTemplateKind.class);

    static {
        put(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.PL, new EmailContent(
                "Potwierdź adres e-mail — {brand} B2B",
                "Potwierdź adres e-mail",
                """
                Dzień dobry,

                dziękujemy za rejestrację w showroomie hurtowym {brand}. Aby dokończyć zakładanie konta, potwierdź \
                adres e-mail przyciskiem poniżej.

                Po potwierdzeniu adresu wniosek trafi do naszego zespołu, a o akceptacji konta poinformujemy \
                w osobnej wiadomości.""",
                "Potwierdź adres e-mail",
                """
                Link jest ważny przez {validity}. Jeśli to nie Ty zakładałeś konto, zignoruj tę wiadomość."""));
        put(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.EN, new EmailContent(
                "Confirm your e-mail address — {brand} B2B",
                "Confirm your e-mail address",
                """
                Hello,

                thank you for registering with the {brand} wholesale showroom. To finish creating your account, \
                confirm your e-mail address with the button below.

                Once your address is confirmed, our team will review your application and let you know in \
                a separate message when your account is approved.""",
                "Confirm e-mail address",
                """
                The link is valid for {validity}. If you did not create this account, please ignore this message."""));
        put(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.CS, new EmailContent(
                "Potvrďte e-mailovou adresu — {brand} B2B",
                "Potvrďte e-mailovou adresu",
                """
                Dobrý den,

                děkujeme za registraci ve velkoobchodním showroomu {brand}. Pro dokončení registrace potvrďte \
                e-mailovou adresu tlačítkem níže.

                Po potvrzení adresy předáme vaši žádost našemu týmu a o schválení účtu vás budeme informovat \
                samostatnou zprávou.""",
                "Potvrdit e-mailovou adresu",
                """
                Odkaz je platný {validity}. Pokud jste účet nezakládali vy, tuto zprávu ignorujte."""));
        put(EmailTemplateKind.VERIFY_EMAIL, CatalogLanguage.UK, new EmailContent(
                "Підтвердьте адресу електронної пошти — {brand} B2B",
                "Підтвердьте адресу електронної пошти",
                """
                Добрий день,

                дякуємо за реєстрацію в оптовому шоурумі {brand}. Щоб завершити створення облікового запису, \
                підтвердьте адресу електронної пошти кнопкою нижче.

                Після підтвердження адреси ваша заявка надійде нашій команді, а про схвалення облікового запису \
                ми повідомимо окремим листом.""",
                "Підтвердити адресу",
                """
                Посилання дійсне протягом {validity}. Якщо ви не створювали обліковий запис, просто проігноруйте \
                цей лист."""));

        put(EmailTemplateKind.ACCOUNT_EXISTS, CatalogLanguage.PL, new EmailContent(
                "Twoje konto w showroomie {brand} B2B",
                "Masz już konto",
                """
                Dzień dobry,

                otrzymaliśmy prośbę o założenie konta w showroomie hurtowym {brand} na ten adres e-mail, ale konto \
                już istnieje. Możesz się po prostu zalogować.""",
                "Zaloguj się",
                """
                Jeśli nie pamiętasz hasła, wybierz „Nie pamiętam hasła” na stronie logowania. Jeśli to nie Ty, \
                zignoruj tę wiadomość."""));
        put(EmailTemplateKind.ACCOUNT_EXISTS, CatalogLanguage.EN, new EmailContent(
                "Your {brand} B2B showroom account",
                "You already have an account",
                """
                Hello,

                we received a request to create a {brand} wholesale showroom account for this e-mail address, \
                but an account already exists. You can simply sign in.""",
                "Sign in",
                """
                If you have forgotten your password, choose “Forgot password” on the sign-in page. If this was \
                not you, please ignore this message."""));
        put(EmailTemplateKind.ACCOUNT_EXISTS, CatalogLanguage.CS, new EmailContent(
                "Váš účet v showroomu {brand} B2B",
                "Účet již máte",
                """
                Dobrý den,

                obdrželi jsme žádost o založení účtu ve velkoobchodním showroomu {brand} pro tuto e-mailovou \
                adresu, ale účet již existuje. Stačí se přihlásit.""",
                "Přihlásit se",
                """
                Pokud si nepamatujete heslo, zvolte na přihlašovací stránce „Zapomenuté heslo“. Pokud jste to \
                nebyli vy, tuto zprávu ignorujte."""));
        put(EmailTemplateKind.ACCOUNT_EXISTS, CatalogLanguage.UK, new EmailContent(
                "Ваш обліковий запис у шоурумі {brand} B2B",
                "У вас уже є обліковий запис",
                """
                Добрий день,

                ми отримали запит на створення облікового запису в оптовому шоурумі {brand} для цієї адреси, \
                але обліковий запис уже існує. Ви можете просто увійти.""",
                "Увійти",
                """
                Якщо ви не пам’ятаєте пароль, оберіть «Забули пароль?» на сторінці входу. Якщо це були не ви, \
                просто проігноруйте цей лист."""));

        put(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.PL, new EmailContent(
                "Konto zaakceptowane — {brand} B2B",
                "Twoje konto jest aktywne",
                """
                Dzień dobry,

                Twoje konto w showroomie hurtowym {brand} zostało zaakceptowane. Po zalogowaniu zobaczysz ceny \
                hurtowe i przygotujesz zestawienie PDF wybranych modeli.""",
                "Zaloguj się",
                """
                W razie pytań skontaktuj się ze swoim opiekunem handlowym."""));
        put(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.EN, new EmailContent(
                "Account approved — {brand} B2B",
                "Your account is active",
                """
                Hello,

                your {brand} wholesale showroom account has been approved. Sign in to see wholesale prices \
                and prepare a PDF line sheet of the styles you choose.""",
                "Sign in",
                """
                If you have any questions, please contact your sales representative."""));
        put(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.CS, new EmailContent(
                "Účet schválen — {brand} B2B",
                "Váš účet je aktivní",
                """
                Dobrý den,

                váš účet ve velkoobchodním showroomu {brand} byl schválen. Po přihlášení uvidíte velkoobchodní \
                ceny a připravíte si PDF přehled vybraných modelů.""",
                "Přihlásit se",
                """
                S případnými dotazy se obraťte na svého obchodního zástupce."""));
        put(EmailTemplateKind.ACCOUNT_APPROVED, CatalogLanguage.UK, new EmailContent(
                "Обліковий запис схвалено — {brand} B2B",
                "Ваш обліковий запис активний",
                """
                Добрий день,

                ваш обліковий запис в оптовому шоурумі {brand} схвалено. Після входу ви побачите оптові ціни \
                та зможете підготувати PDF-добірку вибраних моделей.""",
                "Увійти",
                """
                Якщо у вас виникнуть запитання, зверніться до свого менеджера."""));

        put(EmailTemplateKind.ACCOUNT_REJECTED, CatalogLanguage.PL, new EmailContent(
                "Wniosek o konto — {brand} B2B",
                "Wniosek o konto",
                """
                Dzień dobry,

                dziękujemy za zainteresowanie współpracą z {brand}. Niestety nie możemy teraz aktywować konta \
                w showroomie hurtowym.""",
                "Przejdź do showroomu",
                """
                Jeśli uważasz, że to pomyłka, skontaktuj się z nami — dane kontaktowe znajdziesz na stronie \
                showroomu."""));
        put(EmailTemplateKind.ACCOUNT_REJECTED, CatalogLanguage.EN, new EmailContent(
                "Your account application — {brand} B2B",
                "Your account application",
                """
                Hello,

                thank you for your interest in working with {brand}. Unfortunately, we cannot activate \
                a wholesale showroom account at this time.""",
                "Visit the showroom",
                """
                If you believe this is a mistake, please contact us — you will find our contact details \
                in the showroom."""));
        put(EmailTemplateKind.ACCOUNT_REJECTED, CatalogLanguage.CS, new EmailContent(
                "Žádost o účet — {brand} B2B",
                "Žádost o účet",
                """
                Dobrý den,

                děkujeme za zájem o spolupráci se značkou {brand}. Bohužel vám nyní nemůžeme aktivovat účet \
                ve velkoobchodním showroomu.""",
                "Přejít do showroomu",
                """
                Pokud se domníváte, že jde o omyl, kontaktujte nás — kontaktní údaje najdete v showroomu."""));
        put(EmailTemplateKind.ACCOUNT_REJECTED, CatalogLanguage.UK, new EmailContent(
                "Заявка на обліковий запис — {brand} B2B",
                "Заявка на обліковий запис",
                """
                Добрий день,

                дякуємо за інтерес до співпраці з {brand}. На жаль, зараз ми не можемо активувати обліковий \
                запис в оптовому шоурумі.""",
                "Перейти до шоуруму",
                """
                Якщо ви вважаєте, що це помилка, зв’яжіться з нами — контактні дані є в шоурумі."""));

        put(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.PL, new EmailContent(
                "Ustaw nowe hasło — {brand} B2B",
                "Ustaw nowe hasło",
                """
                Dzień dobry,

                otrzymaliśmy prośbę o zmianę hasła do konta w showroomie hurtowym {brand}. Nowe hasło ustawisz \
                przyciskiem poniżej.""",
                "Ustaw nowe hasło",
                """
                Link jest ważny przez {validity} i można go użyć tylko raz. Jeśli to nie Ty, zignoruj tę \
                wiadomość — hasło pozostanie bez zmian."""));
        put(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.EN, new EmailContent(
                "Set a new password — {brand} B2B",
                "Set a new password",
                """
                Hello,

                we received a request to change the password for your {brand} wholesale showroom account. \
                You can set a new password with the button below.""",
                "Set a new password",
                """
                The link is valid for {validity} and can be used only once. If this was not you, please ignore \
                this message — your password will stay the same."""));
        put(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.CS, new EmailContent(
                "Nastavte si nové heslo — {brand} B2B",
                "Nastavte si nové heslo",
                """
                Dobrý den,

                obdrželi jsme žádost o změnu hesla k vašemu účtu ve velkoobchodním showroomu {brand}. Nové heslo \
                nastavíte tlačítkem níže.""",
                "Nastavit nové heslo",
                """
                Odkaz je platný {validity} a lze jej použít pouze jednou. Pokud jste to nebyli vy, tuto zprávu \
                ignorujte — heslo zůstane beze změny."""));
        put(EmailTemplateKind.PASSWORD_RESET, CatalogLanguage.UK, new EmailContent(
                "Встановіть новий пароль — {brand} B2B",
                "Встановіть новий пароль",
                """
                Добрий день,

                ми отримали запит на зміну пароля до вашого облікового запису в оптовому шоурумі {brand}. \
                Новий пароль можна встановити кнопкою нижче.""",
                "Встановити новий пароль",
                """
                Посилання дійсне протягом {validity}, і його можна використати лише один раз. Якщо це були \
                не ви, проігноруйте цей лист — пароль залишиться без змін."""));

        put(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.PL, new EmailContent(
                "Konto usunięte — {brand} B2B",
                "Konto zostało usunięte",
                """
                Dzień dobry,

                zgodnie z Twoją prośbą usunęliśmy konto w showroomie hurtowym {brand} razem z danymi konta \
                i historią zgód. Z Twoich zestawień usunęliśmy dane osoby kontaktowej i pliki PDF.

                Jeśli zechcesz wrócić do współpracy, możesz w każdej chwili założyć nowe konto.""",
                "Przejdź do showroomu",
                null));
        put(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.EN, new EmailContent(
                "Account deleted — {brand} B2B",
                "Your account has been deleted",
                """
                Hello,

                as requested, we have deleted your {brand} wholesale showroom account together with the account \
                data and consent history. Contact person details and PDF files have been removed from your \
                line sheets.

                If you would like to work with us again, you can create a new account at any time.""",
                "Visit the showroom",
                null));
        put(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.CS, new EmailContent(
                "Účet smazán — {brand} B2B",
                "Váš účet byl smazán",
                """
                Dobrý den,

                na vaši žádost jsme smazali účet ve velkoobchodním showroomu {brand} včetně údajů účtu a historie \
                souhlasů. Z vašich přehledů jsme odstranili údaje kontaktní osoby a soubory PDF.

                Pokud budete chtít znovu spolupracovat, můžete si kdykoli založit nový účet.""",
                "Přejít do showroomu",
                null));
        put(EmailTemplateKind.ACCOUNT_DELETED, CatalogLanguage.UK, new EmailContent(
                "Обліковий запис видалено — {brand} B2B",
                "Ваш обліковий запис видалено",
                """
                Добрий день,

                на ваш запит ми видалили обліковий запис в оптовому шоурумі {brand} разом із даними облікового \
                запису та історією згод. З ваших добірок ми видалили дані контактної особи та PDF-файли.

                Якщо ви захочете знову співпрацювати, ви будь-коли можете створити новий обліковий запис.""",
                "Перейти до шоуруму",
                null));

        put(EmailTemplateKind.STAFF_PENDING_BUYER, CatalogLanguage.PL, new EmailContent(
                "Nowy wniosek o konto kupca — {brand} B2B",
                "Nowy wniosek o konto kupca",
                """
                Kupiec potwierdził adres e-mail i czeka na akceptację konta w showroomie hurtowym {brand}.""",
                "Sprawdź wniosek w panelu",
                """
                Dane kupca zobaczysz po zalogowaniu do panelu — celowo nie ma ich w tej wiadomości."""));

        for (EmailTemplateKind kind : EmailTemplateKind.values()) {
            for (CatalogLanguage language : kind.languages()) {
                if (!DEFAULTS.getOrDefault(kind, Map.of()).containsKey(language)) {
                    throw new IllegalStateException("Missing default e-mail " + kind + "/" + language);
                }
            }
        }
    }

    private EmailTemplateDefaults() {
    }

    private static void put(EmailTemplateKind kind, CatalogLanguage language, EmailContent content) {
        content.validateFor(kind);
        DEFAULTS.computeIfAbsent(kind, k -> new EnumMap<>(CatalogLanguage.class)).put(language, content);
    }

    /** Wzór w języku {@code language} (a gdy ten e-mail w nim nie wychodzi — w języku bazowym). */
    public static EmailContent content(EmailTemplateKind kind, CatalogLanguage language) {
        return DEFAULTS.get(kind).get(kind.resolve(language));
    }
}
