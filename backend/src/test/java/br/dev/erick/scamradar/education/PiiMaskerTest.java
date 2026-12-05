package br.dev.erick.scamradar.education;

import static org.assertj.core.api.Assertions.assertThat;

import br.dev.erick.scamradar.education.model.Leftover;
import br.dev.erick.scamradar.education.model.PiiMasker;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Synthetic data only: the numbers, keys and names below belong to nobody. */
class PiiMaskerTest {

    static final String BR_CODE = "00020126580014br.gov.bcb.pix0136123e4567-e12b-12d1-a456-426655440000"
            + "5204000053039865802BR5913Fulano de Tal6008BRASILIA62070503***63041D3D";

    @Nested
    class Masks {

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', textBlock = """
                Me liga no (11) 98765-4321                 | Me liga no [telefone]
                Me liga no 11 98765-4321                   | Me liga no [telefone]
                Faz o Pix para a chave 11987654321         | Faz o Pix para a chave [telefone]
                WhatsApp +55 11 98765-4321                 | WhatsApp [telefone]
                Meu CPF é 123.456.789-09                   | Meu CPF é [CPF]
                CPF 529.982.247-25                         | CPF [CPF]
                CNPJ 12.345.678/0001-90                    | CNPJ [CNPJ]
                Manda para fulano.tal@gmail.com            | Manda para [e-mail]
                Pague R$ 1.250,00 hoje                     | Pague [valor] hoje
                Preciso de 1.500 reais                     | Preciso de [valor]
                Preciso de 800 reais                       | Preciso de [valor]
                Rende 10 mil por mês                       | Rende [valor] por mês
                chave 3f8a6c1e-2b4d-4e7f-9a1b-5c6d7e8f9a0b | chave [chave Pix]
                """)
        void personalData(String text, String masked) {
            assertThat(PiiMasker.mask(text)).isEqualTo(masked);
        }

        @Test
        void aPixCodeWholeEvenWithTheNameInside() {
            assertThat(PiiMasker.mask("Paga esse: " + BR_CODE + " obrigado"))
                    .isEqualTo("Paga esse: [código Pix] obrigado");
        }

        @Test
        void linksKeepOnlyTheSite() {
            assertThat(PiiMasker.mask("Acesse https://itau-desbloqueio.top/login?id=42 agora"))
                    .isEqualTo("Acesse itau-desbloqueio.top/… agora");
            assertThat(PiiMasker.mask("Entre em itau-desbloqueio.top hoje"))
                    .isEqualTo("Entre em itau-desbloqueio.top hoje");
            assertThat(PiiMasker.mask("Fala comigo: wa.me/5511987654321")).isEqualTo("Fala comigo: wa.me/…");
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource(delimiter = '|', textBlock = """
                Oi vó, é a Bia, tô com celular novo  | Oi vó, é a [nome], tô com celular novo
                oi vó é a bia                        | oi vó é a [nome]
                Aqui é o Pedro Henrique da Silva     | Aqui é o [nome]
                Fala com a Dona Maria das Graças     | Fala com a Dona [nome]
                Mãe, a Rosa ligou                    | Mãe, a [nome] ligou
                João e Maria                         | [nome] e [nome]
                Rosa Maria ligou                     | [nome] ligou
                """)
        void names(String text, String masked) {
            assertThat(PiiMasker.mask(text)).isEqualTo(masked);
        }
    }

    @Nested
    class Keeps {

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "Oi mãe, oi pai, oi vó, oi tia",
                    "Comprei uma rosa para a vizinha",
                    "Graças a Deus deu tudo certo",
                    "Luz cortada desde ontem. Paz e amor",
                    "Abrimos aos domingos",
                    "Moro em São Paulo",
                    "Compre na Magazine Luiza",
                    "Itaú: seu acesso foi bloqueado. Correios: encomenda taxada",
                    "Me liga no [telefone], pague [valor] para [nome]"
                })
        void ordinaryWordsPlacesShopsAndPlaceholders(String text) {
            assertThat(PiiMasker.mask(text)).isEqualTo(text);
        }
    }

    @Nested
    class Leftovers {

        @Test
        void findsWhatIsStillPersonal() {
            assertThat(PiiMasker.leftovers("Me liga no (11) 98765-4321")).containsExactly(Leftover.PHONE);
            assertThat(PiiMasker.leftovers("CPF 123.456.789-09")).containsExactly(Leftover.DOCUMENT);
            assertThat(PiiMasker.leftovers("manda para fulano.tal@gmail.com")).containsExactly(Leftover.EMAIL);
            assertThat(PiiMasker.leftovers("chave 3f8a6c1e-2b4d-4e7f-9a1b-5c6d7e8f9a0b"))
                    .contains(Leftover.PIX_KEY);
            assertThat(PiiMasker.leftovers(BR_CODE)).contains(Leftover.PIX_CODE);
        }

        @Test
        void amountsLinksAndPlaceholdersMayStay() {
            assertThat(PiiMasker.leftovers("Pague R$ 50 no link itau-desbloqueio.top, chave [telefone], CPF [CPF]"))
                    .isEmpty();
        }

        @Test
        void aMaskedTextHasNone() {
            String masked =
                    PiiMasker.mask("Oi, é a Bia. Pix de R$ 950 para 11987654321 ou bia@gmail.com, CPF 123.456.789-09");

            assertThat(PiiMasker.leftovers(masked)).isEmpty();
            assertThat(PiiMasker.mask(masked)).isEqualTo(masked);
        }
    }
}
