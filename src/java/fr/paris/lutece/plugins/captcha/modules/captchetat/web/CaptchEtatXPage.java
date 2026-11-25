package fr.paris.lutece.plugins.captcha.modules.captchetat.web;

import fr.paris.lutece.plugins.captcha.modules.captchetat.service.CaptchEtatService;
import fr.paris.lutece.portal.util.mvc.commons.annotations.View;
import fr.paris.lutece.portal.util.mvc.xpage.MVCApplication;
import fr.paris.lutece.portal.util.mvc.xpage.annotations.Controller;
import fr.paris.lutece.portal.web.xpages.XPage;


import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 * This class manages CaptchEtat XPage interactions.
 */
@RequestScoped
@Named( "captchetat.xpage.captchetat" )
@Controller( xpageName = "captchetat", pageTitleI18nKey = "module.captcha.captchetat.pageTitle", pagePathI18nKey = "module.captcha.captchetat.pagePath" )
public class CaptchEtatXPage extends MVCApplication
{
    private static final long serialVersionUID = 1L;

    private static final String VIEW_REFRESH_CAPTCHA = "refreshCaptcha";

    @Inject
    private CaptchEtatService _captchEtatService;

    /**
     * Generates a new captcha, read by the "new captcha" button of the captcha field: a read view, so that it is requested by GET
     *
     * @param request
     *            the HTTP request
     * @return the JSON of the captcha (uuid, image, audio) or of the error
     */
    @View( VIEW_REFRESH_CAPTCHA )
    public XPage refreshCaptcha( HttpServletRequest request )
    {
        return responseJSON( _captchEtatService.getRefreshJson( ) );
    }
}
