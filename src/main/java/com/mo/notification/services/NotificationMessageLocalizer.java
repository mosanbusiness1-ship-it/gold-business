package com.mo.notification.services;

import java.util.Locale;

import com.mo.core.dtos.NotificationData;

public final class NotificationMessageLocalizer {

    private NotificationMessageLocalizer() {}

    public static String whatsappOrSmsMessage(NotificationData data) {
        String language = languageTag(data.getUserLanguage());

        if ("order_event".equals(data.getEventType())) {
            return orderMessage(data, language);
        }

        if ("need_published".equals(data.getEventType())) {
            if ("fr".equals(language)) return "Bonjour " + name(data) + ",\n\n" + "Un nouveau besoin correspond à vos catégories configurées.\nBesoin: " + value(data.getProductName()) + "\nQuantité: " + data.getProductQuantity() + "\nBudget: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n" + value(data.getDetails()) + "\n\nL'équipe ODM";
            if ("es".equals(language)) return "Hola " + name(data) + ",\n\n" + "Una nueva necesidad coincide con sus categorías configuradas.\nNecesidad: " + value(data.getProductName()) + "\nCantidad: " + data.getProductQuantity() + "\nPresupuesto: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n" + value(data.getDetails()) + "\n\nEquipo ODM";
            return "Hello " + name(data) + ",\n\n" + "A new request matches your configured categories.\nRequest: " + value(data.getProductName()) + "\nQuantity: " + data.getProductQuantity() + "\nBudget: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n" + value(data.getDetails()) + "\n\nODM team";
        }

        if ("auction_published".equals(data.getEventType())) {
            if ("fr".equals(language)) return "Bonjour " + name(data) + ",\n\nUne nouvelle enchère correspond à vos catégories et zones.\nBesoin: " + value(data.getProductName()) + "\nQuantité: " + data.getProductQuantity() + "\nBudget: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\nZone: " + value(data.getDetails()) + "\n\nL'équipe ODM";
            if ("es".equals(language)) return "Hola " + name(data) + ",\n\nUna nueva subasta coincide con sus categorías y zonas.\nNecesidad: " + value(data.getProductName()) + "\nCantidad: " + data.getProductQuantity() + "\nPresupuesto: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\nZona: " + value(data.getDetails()) + "\n\nEquipo ODM";
            return "Hello " + name(data) + ",\n\nA new reverse auction matches your categories and zones.\nRequest: " + value(data.getProductName()) + "\nQuantity: " + data.getProductQuantity() + "\nBudget: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\nArea: " + value(data.getDetails()) + "\n\nODM team";
        }

        if ("auction_won_seller".equals(data.getEventType()) || "auction_won_organisation".equals(data.getEventType())) {
            if ("fr".equals(language)) return "Bonjour " + name(data) + ",\n\nVotre produit « " + value(data.getProductName()) + " » a été sélectionné pour une enchère. Veuillez préparer sa livraison au client.\nMontant: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nL'équipe ODM";
            if ("es".equals(language)) return "Hola " + name(data) + ",\n\nSu producto « " + value(data.getProductName()) + " » ha sido seleccionado en una subasta. Prepare la entrega al cliente.\nImporte: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nEquipo ODM";
            return "Hello " + name(data) + ",\n\nYour product “" + value(data.getProductName()) + "” was selected in a reverse auction. Please prepare delivery to the customer.\nAmount: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nODM team";
        }

        if ("auction_won".equals(data.getEventType()) || "auction_event".equals(data.getEventType())) {
            if ("fr".equals(language)) return "Bonjour " + name(data) + ",\n\nL'enchère est terminée et votre besoin a été attribué à ce produit.\nProduit: " + value(data.getProductName()) + "\nMontant: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nL'équipe ODM";
            if ("es".equals(language)) return "Hola " + name(data) + ",\n\nLa subasta ha terminado y su necesidad ha sido adjudicada a este producto.\nProducto: " + value(data.getProductName()) + "\nImporte: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nEquipo ODM";
            return "Hello " + name(data) + ",\n\nThe reverse auction has ended and your request was awarded to this product.\nProduct: " + value(data.getProductName()) + "\nAmount: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n\nODM team";
        }

        if ("fr".equals(language)) {
            return "Bonjour " + name(data) + ",\n\n"
                    + "Une offre est disponible pour votre besoin.\n"
                    + "Produit: " + value(data.getProductName()) + "\n"
                    + "Quantité: " + data.getProductQuantity() + "\n"
                    + "Montant: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                    + "Détails: " + value(data.getViewDetailsLink()) + "\n\n"
                    + "Merci pour votre confiance.\nL'équipe ODM";
        }

        if ("es".equals(language)) {
            return "Hola " + name(data) + ",\n\n"
                    + "Hay una oferta disponible para su necesidad.\n"
                    + "Producto: " + value(data.getProductName()) + "\n"
                    + "Cantidad: " + data.getProductQuantity() + "\n"
                    + "Monto: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                    + "Detalles: " + value(data.getViewDetailsLink()) + "\n\n"
                    + "Gracias por su confianza.\nEquipo ODM";
        }

        return "Hello " + name(data) + ",\n\n"
                + "An offer is available for your request.\n"
                + "Product: " + value(data.getProductName()) + "\n"
                + "Quantity: " + data.getProductQuantity() + "\n"
                + "Amount: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                + "Details: " + value(data.getViewDetailsLink()) + "\n\n"
                + "Thank you for your trust.\nODM team";
    }

    public static String emailSubject(NotificationData data) {
        String language = languageTag(data.getUserLanguage());
        if ("order_event".equals(data.getEventType())) {
            if ("fr".equals(language)) return "[ODM] Mise à jour de votre commande";
            if ("es".equals(language)) return "[ODM] Actualización de su pedido";
            return "[ODM] Your order update";
        }
        if ("need_published".equals(data.getEventType())) {
            if ("fr".equals(language)) return "[ODM] Nouveau besoin correspondant à vos catégories";
            if ("es".equals(language)) return "[ODM] Nueva necesidad compatible";
            return "[ODM] New matching request";
        }
        if ("auction_published".equals(data.getEventType())) {
            if ("fr".equals(language)) return "[ODM] Nouvelle enchère correspondant à vos critères";
            if ("es".equals(language)) return "[ODM] Nueva subasta compatible";
            return "[ODM] New matching reverse auction";
        }
        if ("auction_won_seller".equals(data.getEventType()) || "auction_won_organisation".equals(data.getEventType())) {
            if ("fr".equals(language)) return "[ODM] Votre produit a remporté l'enchère";
            if ("es".equals(language)) return "[ODM] Su producto ganó la subasta";
            return "[ODM] Your product won the reverse auction";
        }
        if ("auction_won".equals(data.getEventType()) || "auction_event".equals(data.getEventType())) {
            if ("fr".equals(language)) return "[ODM] Résultat de votre enchère";
            if ("es".equals(language)) return "[ODM] Resultado de la subasta";
            return "[ODM] Reverse auction result";
        }
        if ("fr".equals(language)) return "[ODM] Notification produit";
        if ("es".equals(language)) return "[ODM] Notificación de producto";
        return "[ODM] Product notification";
    }

    private static String orderMessage(NotificationData data, String language) {
        String status = value(data.getMatchType());
        String details = value(data.getDetails());

        if ("fr".equals(language)) {
            return "Bonjour " + name(data) + ",\n\n"
                    + "Une commande a été mise à jour sur ODM.\n"
                    + "Produit: " + value(data.getProductName()) + "\n"
                    + "Montant: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                    + "Statut: " + status + "\n"
                    + details + "\n\n"
                    + "Merci de prendre les mesures nécessaires.\nL'équipe ODM";
        }

        if ("es".equals(language)) {
            return "Hola " + name(data) + ",\n\n"
                    + "Se ha actualizado un pedido en ODM.\n"
                    + "Producto: " + value(data.getProductName()) + "\n"
                    + "Monto: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                    + "Estado: " + status + "\n"
                    + details + "\n\n"
                    + "Por favor, tome las medidas necesarias.\nEquipo ODM";
        }

        return "Hello " + name(data) + ",\n\n"
                + "An order has been updated on ODM.\n"
                + "Product: " + value(data.getProductName()) + "\n"
                + "Amount: " + value(data.getProductAmount()) + " " + value(data.getProductCurrency()) + "\n"
                + "Status: " + status + "\n"
                + details + "\n\n"
                + "Please take the necessary action.\nODM team";
    }

    public static String languageTag(String language) {
        if (language == null || language.isBlank()) return "fr";
        return Locale.forLanguageTag(language.replace('_', '-')).getLanguage().toLowerCase(Locale.ROOT);
    }

    private static String name(NotificationData data) {
        if (data.getUserFullName() != null && !data.getUserFullName().isBlank()) return data.getUserFullName();
        return data.getUserName() == null ? "" : data.getUserName();
    }

    private static String value(Object value) {
        return value == null ? "" : value.toString();
    }

    public String localize(String key, String name, String needDescription, int quantity,
                           Object productName, Object amount, Object currency, String detailsLink) {
        NotificationData data = new NotificationData();
        data.setUserName(name);
        data.setUserFullName(name);
        data.setNeedDescription(needDescription);
        data.setProductQuantity(quantity);
        data.setProductName(productName == null ? null : productName.toString());
        data.setViewDetailsLink(detailsLink);
        return whatsappOrSmsMessage(data);
    }
}
