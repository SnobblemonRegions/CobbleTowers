package com.cobbletowers.halloween.vault;

/**
 * The look a vault wears. Every skin shares the vault's machine, timing, hinge and anchors (VaultTransforms, the animation); a skin brings its own
 * models and atlas ({@code assets/cobbletowers/models/<id>/}) and its own cosmetic events ({@code data/cobbletowers/<id>/events.json}).
 */
public enum VaultSkin {
    /** Hollow's Eve's Jack-o'-Lantern Vault (tools/vault/vault_build.py). */
    JACK_O_LANTERN("halloween/jack_o_lantern_vault"),
    /** Tinselpeak's Gift Vault for the Present Pile (tools/vault/gift_build.py). */
    GIFT("christmas/gift_vault");

    /** The model and data path under the cobbletowers namespace. */
    public final String id;

    VaultSkin(String id) {
        this.id = id;
    }
}
