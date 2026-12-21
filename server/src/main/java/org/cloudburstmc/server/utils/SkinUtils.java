package org.cloudburstmc.server.utils;

import lombok.experimental.UtilityClass;
import org.cloudburstmc.api.player.skin.Skin;
import org.cloudburstmc.api.player.skin.data.ImageData;
import org.cloudburstmc.api.player.skin.data.PersonaPiece;
import org.cloudburstmc.api.player.skin.data.PersonaPieceTint;
import org.cloudburstmc.api.player.skin.data.SkinAnimation;
import org.cloudburstmc.protocol.bedrock.data.skin.*;
import tools.jackson.databind.JsonNode;

import java.awt.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

@UtilityClass
public class SkinUtils {

    public static Skin fromSerialized(SerializedSkin skin) {
        Skin newSkin = new Skin(skin.getFullSkinId());
        newSkin.setSkinId(skin.getSkinId());
        newSkin.setPlayFabId(skin.getPlayFabId());
        newSkin.setSkinResourcePatch(skin.getSkinResourcePatch());
        newSkin.setSkinData(new ImageData(skin.getSkinData().getWidth(), skin.getSkinData().getHeight(), skin.getSkinData().getImage()));
        List<SkinAnimation> animations = new ArrayList<>();
        for (AnimationData data : skin.getAnimations()) {
            animations.add(new SkinAnimation(
                    new ImageData(data.getImage().getWidth(), data.getImage().getHeight(), data.getImage().getImage()),
                    data.getTextureType().ordinal(),
                    data.getFrames(),
                    data.getExpressionType().ordinal()));
        }
        newSkin.getAnimations().addAll(animations);
        skin.getPersonaPieces().forEach((piece) -> newSkin.getPersonaPieces().add(new PersonaPiece(piece.getId(), piece.getType(), piece.getPackId(), piece.isDefault(), piece.getProductId())));
        skin.getTintColors().forEach(tint -> newSkin.getTintColors().add(new PersonaPieceTint(
                tint.getType(), tint.getColorsNew().stream().map(SkinUtils::formatColor).toList())));
        newSkin.setCapeData(new ImageData(skin.getCapeData().getWidth(), skin.getCapeData().getHeight(), skin.getCapeData().getImage()));
        newSkin.setGeometryData(skin.getGeometryData());
        newSkin.setGeometryDataEngineVersion(skin.getGeometryDataEngineVersion());
        newSkin.setAnimationData(skin.getAnimationData());
        newSkin.setPremium(skin.isPremium());
        newSkin.setPersona(skin.isPersona());
        newSkin.setCapeOnClassic(skin.isCapeOnClassic());
        newSkin.setCapeId(skin.getCapeId());
        newSkin.setSkinColor(formatColor(skin.getColor()));
        newSkin.setArmSize(skin.getArmSize());
        newSkin.setTrusted(skin.isTrusted());
        newSkin.setOverridingPlayerAppearance(skin.isOverridingPlayerAppearance());
        newSkin.setProfileHash(skin.getProfileHash());
        return newSkin;
    }

    public static SerializedSkin toSerialized(Skin skin) {
        SerializedSkin.Builder builder = SerializedSkin.builder();
        builder.skinId(skin.getSkinId())
                .fullSkinId(skin.getFullSkinId())
                .playFabId(skin.getPlayFabId())
                .skinResourcePatch(skin.getSkinResourcePatch())
                .skinData(org.cloudburstmc.protocol.bedrock.data.skin.ImageData.of(skin.getSkinData().getWidth(), skin.getSkinData().getHeight(), skin.getSkinData().getImage()))
                .capeData(org.cloudburstmc.protocol.bedrock.data.skin.ImageData.of(skin.getCapeData().getWidth(), skin.getCapeData().getHeight(), skin.getCapeData().getImage()))
                .geometryData(skin.getGeometryData())
                .geometryDataEngineVersion(skin.getGeometryDataEngineVersion())
                .animationData(skin.getAnimationData())
                .premium(skin.isPremium())
                .persona(skin.isPersona())
                .capeOnClassic(skin.isCapeOnClassic())
                .capeId(skin.getCapeId())
                .color(parseColor(skin.getSkinColor()))
                .armSize(skin.getArmSize())
                .trusted(skin.isTrusted())
                .overridingPlayerAppearance(skin.isOverridingPlayerAppearance())
                .profileHash(skin.getProfileHash());

        List<AnimationData> animations = new ArrayList<>();
        List<PersonaPieceData> personas = new ArrayList<>();
        List<PersonaPieceTintData> tints = new ArrayList<>();

        skin.getAnimations().forEach(animation -> animations.add(new AnimationData(org.cloudburstmc.protocol.bedrock.data.skin.ImageData.of(animation.getImage().getWidth(), animation.getImage().getHeight(), animation.getImage().getImage()), AnimatedTextureType.values()[animation.getType()], animation.getFrames(), AnimationExpressionType.values()[animation.getExpression()])));
        skin.getPersonaPieces().forEach(piece -> personas.add(new PersonaPieceData(piece.getId(), piece.getType(), piece.getPackId(), piece.isDefault(), piece.getProductId())));
        skin.getTintColors().forEach(tint -> tints.add(new PersonaPieceTintData(
                PersonaPieceType.fromName(tint.getPieceType()),
                tint.getColors().stream().map(SkinUtils::parseColor).toList())));

        builder.animations(animations).personaPieces(personas).tintColors(tints);

        return builder.build();
    }

    public static Skin fromToken(JsonNode skinToken) {
        Skin newSkin = new Skin();

        if (skinToken.has("SkinId")) {
            newSkin.setSkinId(skinToken.get("SkinId").stringValue());
        }
        if (skinToken.has("PlayFabId")) {
            newSkin.setPlayFabId(skinToken.get("PlayFabId").stringValue());
        }
        if (skinToken.has("SkinResourcePatch")) {
            newSkin.setSkinResourcePatch(new String(Base64.getDecoder().decode(skinToken.get("SkinResourcePatch").stringValue()), StandardCharsets.UTF_8));
        }

        newSkin.setSkinData(getImage(skinToken, "Skin"));

        if (skinToken.has("AnimatedImageData")) {
            List<SkinAnimation> animations = new ArrayList<>();
            JsonNode array = skinToken.get("AnimatedImageData");
            for (JsonNode element : array) {
                animations.add(getAnimation(element));
            }
            newSkin.getAnimations().addAll(animations);
        }

        if (skinToken.has("PersonaSkin")) {
            newSkin.setPersona(skinToken.get("PersonaSkin").booleanValue());
            if (skinToken.has("PersonaPieces")) {
                for (JsonNode piece : skinToken.get("PersonaPieces")) {
                    newSkin.getPersonaPieces().add(new PersonaPiece(
                            piece.get("PieceId").stringValue(),
                            piece.get("PieceType").stringValue(),
                            piece.get("PackId").stringValue(),
                            piece.get("IsDefault").booleanValue(),
                            piece.get("ProductId").stringValue()
                    ));
                }
            }
            if (skinToken.has("PieceTintColors")) {
                for (JsonNode node : skinToken.get("PieceTintColors")) {
                    List<String> colors = new ArrayList<>();
                    for (JsonNode color : node.get("Colors")) {
                        colors.add(color.stringValue());
                    }
                    newSkin.getTintColors().add(new PersonaPieceTint(
                            node.get("PieceType").stringValue(),
                            colors
                    ));
                }
            }
        }

        newSkin.setCapeData(getImage(skinToken, "Cape"));

        if (skinToken.has("SkinGeometryData")) {
            newSkin.setGeometryData(new String(Base64.getDecoder().decode(skinToken.get("SkinGeometryData").stringValue()), StandardCharsets.UTF_8));
        }
        if (skinToken.has("SkinAnimationData")) {
            newSkin.setAnimationData(new String(Base64.getDecoder().decode(skinToken.get("SkinAnimationData").stringValue()), StandardCharsets.UTF_8));
        }
        if (skinToken.has("PremiumSkin")) {
            newSkin.setPremium(skinToken.get("PremiumSkin").booleanValue());
        }
        if (skinToken.has("CapeOnClassicSkin")) {
            newSkin.setCapeOnClassic(skinToken.get("CapeOnClassicSkin").booleanValue());
        }
        if (skinToken.has("CapeId")) {
            newSkin.setCapeId(skinToken.get("CapeId").stringValue());
        }
        if (skinToken.has("SkinColor")) {
            newSkin.setSkinColor(skinToken.get("SkinColor").stringValue());
        }
        if (skinToken.has("ArmSize")) {
            newSkin.setArmSize(skinToken.get("ArmSize").stringValue());
        }
        if (skinToken.has("ProfileHash")) {
            newSkin.setProfileHash(skinToken.get("ProfileHash").stringValue());
        }

        return newSkin;
    }

    private static SkinAnimation getAnimation(JsonNode element) {
        float frames = element.get("Frames").floatValue();
        int type = element.get("Type").intValue();
        byte[] data = Base64.getDecoder().decode(element.get("Image").stringValue());
        int width = element.get("ImageWidth").intValue();
        int height = element.get("ImageHeight").intValue();
        int expression = 0;
        if (element.hasNonNull("ExpressionType")) {
            expression = element.get("ExpressionType").intValue();
        }
        return new SkinAnimation(new ImageData(width, height, data), type, frames, expression);
    }

    private static Color parseColor(String value) {
        if (value == null || value.isBlank() || value.equals("#0")) {
            return new Color(0, true);
        }

        String hexadecimal = value.startsWith("#") ? value.substring(1) : value;
        try {
            return switch (hexadecimal.length()) {
                case 6 -> new Color(Integer.parseUnsignedInt(hexadecimal, 16));
                case 8 -> new Color((int) Long.parseLong(hexadecimal, 16), true);
                default -> throw new IllegalArgumentException("Invalid skin color: " + value);
            };
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid skin color: " + value, exception);
        }
    }

    private static String formatColor(Color color) {
        if (color == null || color.getAlpha() == 0) {
            return "#0";
        }
        return String.format(Locale.ROOT, "#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
    }

    private static ImageData getImage(JsonNode token, String name) {
        if (token.has(name + "Data")) {
            byte[] skinImage = Base64.getDecoder().decode(token.get(name + "Data").stringValue());
            if (token.has(name + "ImageHeight") && token.has(name + "ImageWidth")) {
                int width = token.get(name + "ImageWidth").intValue();
                int height = token.get(name + "ImageHeight").intValue();
                return new ImageData(width, height, skinImage);
            } else {
                return switch (skinImage.length / 4) {
                    case 2048 -> new ImageData(64, 32, skinImage);
                    case 4096 -> new ImageData(64, 64, skinImage);
                    case 8192 -> new ImageData(128, 64, skinImage);
                    case 16384 -> new ImageData(128, 128, skinImage);
                    default -> ImageData.EMPTY;
                };
            }
        }
        return ImageData.EMPTY;
    }
}
