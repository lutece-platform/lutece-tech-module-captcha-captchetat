package fr.paris.lutece.plugins.captcha.modules.captchetat.service;

import fr.paris.lutece.plugins.captcha.modules.captchetat.business.CaptchEtatData;
import fr.paris.lutece.plugins.captcha.service.ICaptchaEngine;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.web.LocalVariables;
import fr.paris.lutece.portal.web.l10n.LocaleService;
import fr.paris.lutece.util.html.HtmlTemplate;
import fr.paris.lutece.util.httpaccess.HttpAccess;
import fr.paris.lutece.util.httpaccess.HttpAccessException;
import fr.paris.lutece.util.httpaccess.InvalidResponseStatus;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import fr.paris.lutece.util.httpaccess.HttpAccessService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.core.MediaType;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.core5.http.HttpHeaders;
import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Named( "captchEtatService" )
@ApplicationScoped
public class CaptchEtatService implements ICaptchaEngine
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog API_ERRORS = new RepeatedErrorLog( LOGGER );
    // The failures in progress, one for each message and status
    private static final Set<String> CURRENT_KEYS = ConcurrentHashMap.newKeySet( );
    private static final String ERROR_DATA = "CaptchEtat: Technical error during data generation";
    private static final String ERROR_IMAGE = "CaptchEtat: JSON call error";
    private static final String ERROR_AUDIO = "CaptchEtat: Audio call error";
    private static final String ERROR_VALIDATION = "Unexpected error during CaptchEtat validation";
    private static final String TEMPLATE_CAPTCHA = "skin/plugins/captcha/modules/captchetat/captchetat.html";

    private static final String PROPERTY_TOKEN_URL = "captchetat.api.token.url";
    private static final String PROPERTY_API_URL = "captchetat.api.url";
    private static final String PROPERTY_CLIENT_ID = "captchetat.client.id";
    private static final String PROPERTY_CLIENT_SECRET = "captchetat.client.secret";
    private static final String PROPERTY_GRANT_TYPE = "captchetat.api.grant_type";
    private static final String PROPERTY_SCOPE = "captchetat.api.scope";
    private static final String PROPERTY_PATH_VALIDATE = "captchetat.api.path.validate";
    private static final String PROPERTY_PATH_ENDPOINT = "captchetat.api.path.endpoint";
    private static final String PROPERTY_CAPTCHA_CONTEXT = "captchetat.api.context";

    private static final String CAPTCHA_PROVIDER = "CaptchEtat";
    private static final String DEFAULT_PATH_ENDPOINT = "/simple-captcha-endpoint";
    private static final String DEFAULT_PATH_VALIDATE = "/valider-captcha";
    private static final String DEFAULT_GRANT_TYPE = "client_credentials";
    private static final String DEFAULT_CAPTCHA_CONTEXT = "captchaFR";
    private static final String DEFAULT_SCOPE = "piste.captchetat";

    private static final String API_KEY_ACCESS_TOKEN = "access_token";
    private static final String API_KEY_EXPIRES_IN = "expires_in";
    private static final String UUID = "uuid";
    private static final String CODE = "code";
    private static final String IMAGEB_64 = "imageb64";

    private static final String PREFIX_BEARER = "Bearer ";
    private static final String MIME_TYPE_AUDIO_WAV_X_WAV = "audio/x-wav, audio/wav";
    private static final String AUDIO_WAV_BASE_64 = "data:audio/wav;base64,";

    private static final String PARAMETER_UUID = "captchetat_uuid";
    private static final String PARAMETER_CODE = "captchetat_answer";
    private static final String PARAMETER_IMAGE_DATA = "captchetat_image_data";
    private static final String PARAMETER_SOUND_DATA = "captchetat_sound_data";

    private static final String PARAM_GRANT_TYPE = "grant_type";
    private static final String PARAM_CLIENT_ID = "client_id";
    private static final String PARAM_CLIENT_SECRET = "client_secret";
    private static final String PARAM_SCOPE = "scope";


    private String _strAccessToken;
    private long _lTokenExpirationTime;

    @Override
    public String getCaptchaEngineName( )
    {
        return CAPTCHA_PROVIDER;
    }

    @Override
    public boolean validate( HttpServletRequest request )
    {
        String strUuid = request.getParameter( PARAMETER_UUID );
        String strCode = request.getParameter( PARAMETER_CODE );

        if ( strUuid == null || strCode == null )
        {
            return false;
        }

        return validateApi( strUuid, strCode );
    }

    /**
     * JSON of a new captcha for the refresh button of the widget: uuid, image and audio (null without sound), or an error
     *
     * @return the JSON
     */
    public String getRefreshJson( )
    {
        try
        {
            CaptchEtatData data = generateCaptchaData( );

            if ( data != null )
            {
                ObjectNode json = new ObjectMapper( ).createObjectNode( );
                json.put( "uuid", data.getUuid( ) );
                json.put( "image", data.getImageBase64( ) );

                if ( data.getAudioBase64( ) != null )
                {
                    json.put( "audio", data.getAudioBase64( ) );
                }
                else
                {
                    json.putNull( "audio" );
                }
                return json.toString( );
            }
            return "{\"error\": \"Impossible de récupérer les données Captcha\"}";
        }
        catch( Exception e )
        {
            logError( "Error refreshing CaptchEtat", e );
            return "{\"error\": \"Erreur interne serveur\"}";
        }
    }

    public CaptchEtatData generateCaptchaData( )
    {
        try
        {
            String strToken = getAccessToken( );
            String strApiBaseUrl = AppPropertiesService.getProperty( PROPERTY_API_URL ) +
                    AppPropertiesService.getProperty( PROPERTY_PATH_ENDPOINT, DEFAULT_PATH_ENDPOINT );
            String strContext = AppPropertiesService.getProperty( PROPERTY_CAPTCHA_CONTEXT, DEFAULT_CAPTCHA_CONTEXT );

            String strUrlImg = buildCaptchaUrl( strApiBaseUrl, strContext, "image", null );
            JsonNode strCaptchaResponse;
            try
            {
                strCaptchaResponse = getCaptchaIMG( strUrlImg, strToken );
            }
            catch( InvalidResponseStatus e )
            {
                if ( !isTokenRejected( e ) )
                {
                    throw e;
                }
                // token rejected before its expiry (revoked, secret rotated): one new token, one new try
                strToken = renewAccessToken( strToken );
                strCaptchaResponse = getCaptchaIMG( strUrlImg, strToken );
            }

            if ( strCaptchaResponse != null )
            {
                CaptchEtatData data = new CaptchEtatData( );
                String strUuid = strCaptchaResponse.path( UUID ).asText( );
                String strImageB64 = strCaptchaResponse.path( IMAGEB_64 ).asText( );

                data.setUuid( strUuid );
                data.setImageBase64( strImageB64 );

                String strUrlSound = buildCaptchaUrl( strApiBaseUrl, strContext, "sound", strUuid );
                byte[] soundBytes = getCaptchaSound( strUrlSound, strToken );

                if ( soundBytes != null && soundBytes.length > 0 )
                {
                    String strSoundB64 = Base64.getEncoder( ).encodeToString( soundBytes );
                    data.setAudioBase64( AUDIO_WAV_BASE_64 + strSoundB64 );
                }

                return data;
            }
        }
        catch ( Exception e )
        {
            logError( ERROR_DATA, e );
        }

        return null;
    }

    /**
     * Renders the captcha form fields with the CaptchEtat template.
     * <p>
     * The returned string is HTML rendered by the application from its template, every value escaped there. Under the
     * always-on HTML auto-escaping of FreeMarker (LUT-33153), a String put in a model prints as text: the consumer that
     * puts it in its model wraps it with {@code HtmlMarkup.of( strHtml )} and writes it {@code ${captcha}}, never with
     * {@code ?no_esc}.
     * </p>
     *
     * @return the HTML of the captcha, to be wrapped with {@code HtmlMarkup.of} by the consumer
     */
    @Override
    public String getHtmlCode( )
    {
        Map<String, Object> model = new HashMap<>( );

        CaptchEtatData data = generateCaptchaData( );

        if ( data != null )
        {
            model.put( PARAMETER_UUID, data.getUuid( ) );
            model.put( PARAMETER_IMAGE_DATA, data.getImageBase64( ) );

            if ( data.getAudioBase64( ) != null )
            {
                model.put( PARAMETER_SOUND_DATA, data.getAudioBase64( ) );
            }
        }
        else
        {
            // The failure is already written with its cause
            LOGGER.debug( "CaptchEtat: the captcha is displayed without its data" );
        }

        // The language of the page the captcha is in (or of the site), not the one of the server
        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_CAPTCHA, LocaleService.getContextUserLocale( LocalVariables.getRequest( ) ), model );
        return template.getHtml( );
    }


    private String buildCaptchaUrl( String strBaseUrl, String strContext, String strType, String strUuid )
    {
        StringBuilder sbUrl = new StringBuilder( strBaseUrl );
        sbUrl.append( strBaseUrl.contains( "?" ) ? "&" : "?" );
        sbUrl.append( "get=" ).append( strType );
        sbUrl.append( "&c=" ).append( URLEncoder.encode( strContext, StandardCharsets.UTF_8 ) );

        if ( strUuid != null )
        {
            sbUrl.append( "&t=" ).append( URLEncoder.encode( strUuid, StandardCharsets.UTF_8 ) );
        }
        return sbUrl.toString( );
    }

    private JsonNode getCaptchaIMG( String strUrl, String strToken ) throws InvalidResponseStatus
    {
        HttpAccess httpAccess = new HttpAccess( );
        Map<String, String> headers = new HashMap<>( );
        headers.put( HttpHeaders.AUTHORIZATION, PREFIX_BEARER + strToken );
        headers.put( HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON );

        try
        {
            String strResponseJson = httpAccess.doGet( strUrl, null, null, headers );
            if ( strResponseJson != null )
            {
                JsonNode node = new ObjectMapper( ).readTree( strResponseJson );
                answered( ERROR_IMAGE );
                answered( ERROR_DATA );
                return node;
            }
            failed( ERROR_IMAGE, "empty answer", new HttpAccessException( "empty answer", null ) );
        }
        catch( InvalidResponseStatus e )
        {
            if ( isTokenRejected( e ) )
            {
                throw e;
            }
            logError( ERROR_IMAGE, e );
        }
        catch( Exception e )
        {
            logError( ERROR_IMAGE, e );
        }
        return null;
    }

    /**
     * Tells whether the API refused the access token (HTTP 401)
     *
     * @param e
     *            the error of the call
     * @return true if the token was refused
     */
    private static boolean isTokenRejected( InvalidResponseStatus e )
    {
        return e.getResponseStatus( ) == HttpStatus.SC_UNAUTHORIZED;
    }

    /**
     * Forgets a token refused by the API and requests a new one
     *
     * @param strRejectedToken
     *            the refused token
     * @return the new token
     * @throws HttpAccessException
     *             if the token cannot be obtained
     */
    private synchronized String renewAccessToken( String strRejectedToken ) throws HttpAccessException
    {
        if ( strRejectedToken != null && strRejectedToken.equals( _strAccessToken ) )
        {
            LOGGER.debug( "CaptchEtat: access token refused by the API, a new token is requested" );
            _strAccessToken = null;
        }
        return getAccessToken( );
    }

    private byte[] getCaptchaSound( String strUrl, String strToken )
    {
        HttpGet httpGet = new HttpGet( strUrl );
        httpGet.setHeader( HttpHeaders.AUTHORIZATION, PREFIX_BEARER + strToken );
        httpGet.setHeader( HttpHeaders.ACCEPT, MIME_TYPE_AUDIO_WAV_X_WAV );

        CloseableHttpClient httpClient = HttpAccessService.getInstance( ).getHttpClient( );

        try ( CloseableHttpResponse response = httpClient.execute( httpGet ) )
        {
            if ( response.getCode( ) == HttpStatus.SC_OK )
            {
                byte [ ] sound = EntityUtils.toByteArray( response.getEntity( ) );
                answered( ERROR_AUDIO );
                return sound;
            }
            failed( ERROR_AUDIO, "HTTP status " + response.getCode( ), new HttpAccessException( "HTTP status", null ) );
        }
        catch ( Exception e )
        {
            logError( ERROR_AUDIO, e );
        }
        return null;
    }

    /**
     * Logs a failure, written once then counted as long as it lasts. The message of an HTTP or JSON failure may quote the answer of the API: only its status or its type is written.
     *
     * @param strMessage
     *            the message
     * @param e
     *            the failure
     */
    private static void logError( String strMessage, Exception e )
    {
        if ( e instanceof InvalidResponseStatus )
        {
            failed( strMessage, "HTTP status " + ( (InvalidResponseStatus) e ).getResponseStatus( ), e );
        }
        else if ( e instanceof HttpAccessException || e instanceof JsonProcessingException )
        {
            failed( strMessage, RepeatedErrorLog.describe( e ), e );
        }
        else
        {
            CURRENT_KEYS.add( strMessage );
            API_ERRORS.error( strMessage, strMessage, e );
        }
    }

    /**
     * Writes a failure without the message of its exception, once then counted
     *
     * @param strMessage
     *            the message
     * @param strReason
     *            the status or the type of the failure
     * @param e
     *            the failure
     */
    private static void failed( String strMessage, String strReason, Exception e )
    {
        String strText = strMessage + ": " + strReason;
        CURRENT_KEYS.add( strText );
        API_ERRORS.errorWithoutException( strText, strText, e );
    }

    /**
     * Tells that the API answered: the failures written with this message are over
     *
     * @param strMessage
     *            the message
     */
    private static void answered( String strMessage )
    {
        long lCount = 0;

        for ( String strKey : CURRENT_KEYS )
        {
            if ( strKey.startsWith( strMessage ) && CURRENT_KEYS.remove( strKey ) )
            {
                lCount += API_ERRORS.end( strKey );
            }
        }

        if ( lCount > 0 )
        {
            LOGGER.info( "CaptchEtat: the API answers again after {} failure(s) on this instance ({})", lCount, strMessage );
        }
    }

    public synchronized String getAccessToken( ) throws HttpAccessException
    {
        if ( _strAccessToken != null && System.currentTimeMillis( ) < _lTokenExpirationTime )
        {
            return _strAccessToken;
        }

        HttpAccess httpAccess = new HttpAccess( );
        Map<String, String> params = new HashMap<>( );
        params.put( PARAM_GRANT_TYPE, AppPropertiesService.getProperty( PROPERTY_GRANT_TYPE, DEFAULT_GRANT_TYPE ) );
        params.put( PARAM_CLIENT_ID, AppPropertiesService.getProperty( PROPERTY_CLIENT_ID ) );
        params.put( PARAM_CLIENT_SECRET, AppPropertiesService.getProperty( PROPERTY_CLIENT_SECRET ) );
        params.put( PARAM_SCOPE, AppPropertiesService.getProperty( PROPERTY_SCOPE, DEFAULT_SCOPE ) );

        String strResponse = httpAccess.doPost( AppPropertiesService.getProperty( PROPERTY_TOKEN_URL ), params );

        try
        {
            ObjectMapper mapper = new ObjectMapper( );
            JsonNode root = mapper.readTree( strResponse );
            _strAccessToken = root.path( API_KEY_ACCESS_TOKEN ).asText( );
            long expiresIn = root.path( API_KEY_EXPIRES_IN ).asLong( );
            _lTokenExpirationTime = System.currentTimeMillis( ) + ( ( expiresIn - 60 ) * 1000 );

            LOGGER.debug( "New CaptchEtat token generated" );
        }
        catch( Exception e )
        {
            // without the cause: its message may quote the token
            throw new HttpAccessException( "JSON Token Parsing Error: " + e.getClass( ).getSimpleName( ), null );
        }

        return _strAccessToken;
    }

    private static String postValidation( String strUrl, String strJsonBody, String strToken ) throws HttpAccessException
    {
        HttpAccess httpAccess = new HttpAccess( );
        Map<String, String> headers = new HashMap<>( );
        headers.put( HttpHeaders.AUTHORIZATION, PREFIX_BEARER + strToken );
        headers.put( HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON );

        return httpAccess.doPostJSON( strUrl, strJsonBody, headers, null );
    }

    public boolean validateApi( String strUuid, String strCode )
    {
        if ( strUuid == null || strCode == null || strUuid.isEmpty( ) || strCode.isEmpty( ) )
        {
            return false;
        }

        try
        {
            String strToken = getAccessToken( );
            String strPathValidate = AppPropertiesService.getProperty( PROPERTY_PATH_VALIDATE, DEFAULT_PATH_VALIDATE );

            String strUrl = AppPropertiesService.getProperty( PROPERTY_API_URL ) + strPathValidate;

            ObjectMapper mapper = new ObjectMapper( );
            ObjectNode jsonNode = mapper.createObjectNode( );
            jsonNode.put( UUID, strUuid );
            jsonNode.put( CODE, strCode );
            String strJsonBody = mapper.writeValueAsString( jsonNode );

            String strResponse;
            try
            {
                strResponse = postValidation( strUrl, strJsonBody, strToken );
            }
            catch( InvalidResponseStatus e )
            {
                if ( !isTokenRejected( e ) )
                {
                    throw e;
                }
                strResponse = postValidation( strUrl, strJsonBody, renewAccessToken( strToken ) );
            }

            if ( strResponse != null )
            {
                answered( ERROR_VALIDATION );
                return "true".equalsIgnoreCase( strResponse.trim( ) ) || strResponse.contains( "\"success\":true" );
            }
        }
        catch( Exception e )
        {
            logError( ERROR_VALIDATION, e );
        }

        return false;
    }
}
