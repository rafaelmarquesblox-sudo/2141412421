# THE HOLLOW: THE LAST DAYS v20.0 - ULTIMATE REWORK

## Correcoes Criticas da v19 -> v20
1. **TabCompleter Completo (`HollowCommandHandler.java`):** Agora todos os subcomandos, itens, reliquias (1..9), quadros (15), sons (4) e jogadores aparecem no autocompletar (Tab) ao digitar `/hollow `.
2. **Correcao do `pack.mcmeta` no Paper 26.3:** Adicionados `min_format` e `max_format` no Datapack e Resource Pack (zero avisos `JsonParseException` no console).
3. **Quadros da Piramide Nao Caem Mais:** Criada parede solida de apoio atras dos quadros na camara superior (`dz = -4`) e no sarcofago (`dx = -4`).
4. **Cores Sem Simbolo `§` Bugado (`TextUtil.java`):** Todos os textos de ActionBar, chat e GUI usam `LegacyComponentSerializer`.
5. **Protecao de Itens Customizados (`BlockPlaceEvent`):** Nao da mais para perder a Lanterna Estatica ou a Chave de Arenito colocando sem querer no chao.
6. **Fotos Salvas em PNG Real (`setPixelColor`):** Sem metodos depreciados; as fotos ficam em `plugins/TheHollow/photos/map_<id>.png`.
7. **Vigia Sombrio Melhorado:** Armadura de couro pintada de preto, suporte a cavernas subterraneas e limpeza automatica ao desligar o servidor.

## Novidades da v20.0
- **Album GUI Interativo (`/hollow album`):** Menu de 27 slots mostrando as 9 imagens raras descobertas, fase, dia real e paranoia.
- **2 Novos Itens Customizados (12 no total — CMD 1401 a 1412):**
  * **Amuleto de Calma (`CMD 1411`, `/hollow giveitem amulet`):** Reduz 25% da paranoia e bloqueia anomalias por 5 minutos.
  * **Camera Analogica Quebrada (`CMD 1412`, `/hollow giveitem camera`):** Clique direito tira uma foto granulada real do lugar onde voce esta (cooldown de 2 min).
- **2 Novas Anomalias (12 categorias: `0` a `11`):**
  * **Cat 10 (`Pesadelo na Cama`):** Pode ocorrer ao dormir em paranoia alta na Fase 2+ (silhueta aos pes da cama + sussurro + cegueira breve).
  * **Cat 11 (`Eco de Chat Corrompido`):** Mensagem privada falsa imitando outro jogador real do servidor seguida de lamento distante.
- **Decaimento Natural de Paranoia:** Dormir em paz ou ficar no sol de dia reduz paranoia gradualmente.
- **Novo Comando de Teste de Sons:** `/hollow sound <sand_static|laugh|wail|whisper>` e `/hollow event [0-11]`.

## SHA-1 do Resource Pack v20
`da7c4201bf39a4ca1a540585402d2a978a199e4f`
